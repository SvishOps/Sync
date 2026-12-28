/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "qrcodeimageprovider.h"
#include "qrcodegen.hpp"

#include "core/backends/lan/lanlinkprovider.h"
#include "core/kdeconnectconfig.h"

#include <QCryptographicHash>
#include <QHostAddress>
#include <QJsonDocument>
#include <QJsonObject>
#include <QMutexLocker>
#include <QNetworkInterface>
#include <QPainter>
#include <QProcess>
#include <QSslCertificate>

#ifdef SYNC_QT_BLUETOOTH
#include <QBluetoothAddress>
#include <QBluetoothLocalDevice>
#endif

#ifdef Q_OS_WIN
#include <windows.h>
#include <shellapi.h>
#endif

namespace {

bool isVirtualOrFilteredInterface(const QNetworkInterface &iface)
{
    const auto flags = iface.flags();
    if (!flags.testFlag(QNetworkInterface::IsUp)
        || !flags.testFlag(QNetworkInterface::IsRunning)
        || flags.testFlag(QNetworkInterface::IsLoopBack)
        || flags.testFlag(QNetworkInterface::IsPointToPoint)) {
        return true;
    }

    const QString name = (iface.name() + QLatin1Char(' ') + iface.humanReadableName()).toLower();
    static const QStringList blockedKeywords = {
        QStringLiteral("wsl"),
        QStringLiteral("vethernet"),
        QStringLiteral("hyper-v"),
        QStringLiteral("docker"),
        QStringLiteral("br-"),
        QStringLiteral("veth"),
        QStringLiteral("virbr"),
        QStringLiteral("vmware"),
        QStringLiteral("vmnet"),
        QStringLiteral("virtualbox"),
        QStringLiteral("vbox"),
        QStringLiteral("tailscale"),
        QStringLiteral("zerotier"),
        QStringLiteral("loopback"),
        QStringLiteral("hamachi")
    };
    for (const QString &kw : blockedKeywords) {
        if (name.contains(kw)) {
            return true;
        }
    }
    return false;
}

bool isLinkLocalIpv4(const QHostAddress &addr)
{
    const quint32 ip = addr.toIPv4Address();
    // 169.254.0.0/16
    return (ip & 0xFFFF0000u) == 0xA9FE0000u;
}

bool isRfc1918Ipv4(const QHostAddress &addr)
{
    const quint32 ip = addr.toIPv4Address();
    // 10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16
    return ((ip & 0xFF000000u) == 0x0A000000u)
        || ((ip & 0xFFF00000u) == 0xAC100000u)
        || ((ip & 0xFFFF0000u) == 0xC0A80000u);
}

bool isVpnMeshIpv4(const QHostAddress &addr)
{
    const quint32 ip = addr.toIPv4Address();
    // 100.64.0.0/10 (CGNAT / VPN mesh)
    return (ip & 0xFFC00000u) == 0x64400000u;
}

QString detectPhysicalLanIpv4()
{
    QString vpnCandidate;
    QString fallbackCandidate;
    const auto interfaces = QNetworkInterface::allInterfaces();
    for (const QNetworkInterface &iface : interfaces) {
        if (isVirtualOrFilteredInterface(iface)) {
            continue;
        }
        const QString ifaceName = (iface.name() + QLatin1Char(' ') + iface.humanReadableName()).toLower();
        const bool isVpnIface = ifaceName.contains(QStringLiteral("wireguard")) || ifaceName.contains(QStringLiteral("wg"));
        const auto type = iface.type();
        const bool isPreferredType = !isVpnIface && (type == QNetworkInterface::Wifi || type == QNetworkInterface::Ethernet);
        for (const QNetworkAddressEntry &entry : iface.addressEntries()) {
            const QHostAddress ip = entry.ip();
            if (ip.protocol() != QAbstractSocket::IPv4Protocol || ip.isLoopback() || isLinkLocalIpv4(ip)) {
                continue;
            }
            const QString ipStr = ip.toString();
            if (isPreferredType && isRfc1918Ipv4(ip)) {
                return ipStr;
            }
            if ((isVpnIface || isVpnMeshIpv4(ip)) && vpnCandidate.isEmpty()) {
                vpnCandidate = ipStr;
            } else if (fallbackCandidate.isEmpty() || isRfc1918Ipv4(ip)) {
                fallbackCandidate = ipStr;
            }
        }
    }
    return !fallbackCandidate.isEmpty() ? fallbackCandidate : vpnCandidate;
}

QString detectBluetoothMac()
{
#ifdef SYNC_QT_BLUETOOTH
    QBluetoothLocalDevice localDevice;
    if (localDevice.isValid()) {
        const QBluetoothAddress addr = localDevice.address();
        if (!addr.isNull()) {
            return addr.toString().toUpper();
        }
    }
#endif
    return QString();
}

bool detectWindowsFirewallConfigured()
{
#ifdef Q_OS_WIN
    auto ruleEnabled = [](const QString &ruleName) {
        QProcess proc;
        proc.start(QStringLiteral("netsh"),
                   {QStringLiteral("advfirewall"), QStringLiteral("firewall"),
                    QStringLiteral("show"), QStringLiteral("rule"),
                    QStringLiteral("name=") + ruleName});
        if (!proc.waitForFinished(2500)) {
            proc.kill();
            return false;
        }
        const QString out = QString::fromLocal8Bit(proc.readAllStandardOutput());
        return proc.exitCode() == 0 && out.contains(QStringLiteral("Enabled:"), Qt::CaseInsensitive)
               && out.contains(QStringLiteral("Yes"), Qt::CaseInsensitive);
    };
    return ruleEnabled(QStringLiteral("Sync (TCP 1714-1764)"))
        && ruleEnabled(QStringLiteral("Sync (UDP 1714-1764)"));
#else
    return true;
#endif
}

} // namespace

QrPairingHelper::QrPairingHelper(QObject *parent)
    : QObject(parent)
{
    refresh();
}

void QrPairingHelper::refresh()
{
    QString lanIp;
    QString btAddress;
    QString deviceId;
    QString deviceName;
    QString certFingerprint;
    int port = 1716;
    const QByteArray payloadUtf8 = buildCompactPairingPayload(
        &lanIp,
        &btAddress,
        &deviceId,
        &deviceName,
        &certFingerprint,
        &port);
    const QString payloadJson = QString::fromUtf8(payloadUtf8);
    const bool fwOk = detectWindowsFirewallConfigured();

    {
        QMutexLocker locker(&m_mutex);
        m_lanIp = lanIp;
        m_btAddress = btAddress;
        m_firewallConfigured = fwOk;
        m_deviceId = deviceId;
        m_deviceName = deviceName;
        m_certFingerprint = certFingerprint;
        m_port = port;
        m_payloadUtf8 = payloadUtf8;
        m_payloadJson = payloadJson;
    }
    Q_EMIT pairingInfoChanged();
}

QByteArray QrPairingHelper::cachedPayloadUtf8() const
{
    QMutexLocker locker(&m_mutex);
    return m_payloadUtf8;
}

bool QrPairingHelper::configureWindowsFirewall()
{
#ifdef Q_OS_WIN
    const wchar_t *params = L"-NoProfile -ExecutionPolicy Bypass -Command \""
        L"netsh advfirewall firewall delete rule name='Sync (TCP 1714-1764)' 2>&1 | Out-Null; "
        L"netsh advfirewall firewall delete rule name='Sync (UDP 1714-1764)' 2>&1 | Out-Null; "
        L"netsh advfirewall firewall add rule name='Sync (TCP 1714-1764)' dir=in action=allow protocol=TCP localport=1714-1764 profile=any enable=yes; "
        L"netsh advfirewall firewall add rule name='Sync (UDP 1714-1764)' dir=in action=allow protocol=UDP localport=1714-1764 profile=any enable=yes; "
        L"Get-WmiObject -Namespace root\\wmi -Class MSPower_DeviceEnable -ErrorAction SilentlyContinue | "
        L"Where-Object { $_.InstanceName -match 'BTH|VID_8087' } | ForEach-Object { $_.Enable = $false; [void]$_.Put() }\"";
    HINSTANCE res = ShellExecuteW(nullptr, L"runas", L"powershell.exe", params, nullptr, SW_HIDE);
    const bool launched = reinterpret_cast<intptr_t>(res) > 32;
    if (launched) {
        refresh();
    }
    return launched;
#else
    return true;
#endif
}

QByteArray QrPairingHelper::buildCompactPairingPayload(QString *outLanIp,
                                                       QString *outBtAddress,
                                                       QString *outDeviceId,
                                                       QString *outDeviceName,
                                                       QString *outCertFingerprint,
                                                       int *outPort)
{
    KdeConnectConfig &cfg = KdeConnectConfig::instance();
    const QString devId = cfg.deviceId();
    const QString devName = cfg.name();
    const QString lanIp = detectPhysicalLanIpv4();
    const int port = static_cast<int>(LanLinkProvider::UDP_PORT);
    const bool btEnabled = !cfg.disabledLinkProviders().contains(QStringLiteral("bluetooth"));
    const QString btMac = btEnabled ? detectBluetoothMac() : QString();
    const QString certHex = QString::fromLatin1(cfg.certificate().digest(QCryptographicHash::Sha256).toHex());

    if (outLanIp) *outLanIp = lanIp;
    if (outBtAddress) *outBtAddress = btMac;
    if (outDeviceId) *outDeviceId = devId;
    if (outDeviceName) *outDeviceName = devName;
    if (outCertFingerprint) *outCertFingerprint = certHex;
    if (outPort) *outPort = port;

    QJsonObject obj;
    obj.insert(QStringLiteral("v"), 1);
    obj.insert(QStringLiteral("id"), devId);
    obj.insert(QStringLiteral("name"), devName);
    obj.insert(QStringLiteral("ip"), lanIp);
    obj.insert(QStringLiteral("port"), port);
    obj.insert(QStringLiteral("bt"), btMac.isEmpty() ? QJsonValue(QJsonValue::Null) : QJsonValue(btMac));
    obj.insert(QStringLiteral("cert"), certHex);

    return QJsonDocument(obj).toJson(QJsonDocument::Compact);
}

QrCodeImageProvider::QrCodeImageProvider(QrPairingHelper *helper)
    : QQuickImageProvider(QQuickImageProvider::Image)
    , m_helper(helper)
{
}

QImage QrCodeImageProvider::requestImage(const QString & /*id*/, QSize *size, const QSize &requestedSize)
{
    const QByteArray payload = m_helper ? m_helper->cachedPayloadUtf8() : QrPairingHelper::buildCompactPairingPayload();
    if (payload.isEmpty()) {
        return {};
    }

    try {
        const qrcodegen::QrCode qr = qrcodegen::QrCode::encodeText(payload.constData(), qrcodegen::QrCode::Ecc::MEDIUM);

        const int qrSize = qr.getSize();
        const int quietZone = 4;
        const int totalModules = qrSize + quietZone * 2;
        const int targetMinPx = requestedSize.isValid() ? qMax(requestedSize.width(), requestedSize.height()) : 320;
        const int scale = qMax(6, targetMinPx / qMax(1, totalModules));
        const int imgDim = totalModules * scale;

        QImage img(imgDim, imgDim, QImage::Format_ARGB32);
        img.fill(Qt::white);

        QPainter painter(&img);
        painter.setPen(Qt::NoPen);
        painter.setBrush(Qt::black);

        for (int y = 0; y < qrSize; ++y) {
            for (int x = 0; x < qrSize; ++x) {
                if (qr.getModule(x, y)) {
                    painter.drawRect((x + quietZone) * scale, (y + quietZone) * scale, scale, scale);
                }
            }
        }
        painter.end();

        if (size) {
            *size = img.size();
        }
        return img;
    } catch (const std::exception &) {
        return {};
    }
}
