/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "cloudlinkprovider.h"
#include "clouddevicelink.h"
#include "core_debug.h"
#include "kdeconnectconfig.h"

#include <QCryptographicHash>
#include <QJsonDocument>
#include <QJsonObject>
#include <QRandomGenerator>
#include <QSslCertificate>
#include <QUrl>
#include <QtEndian>

namespace {

QByteArray buildWebSocketFrame(quint8 opcode, const QByteArray &payload)
{
    QByteArray frame;
    frame.append(static_cast<char>(0x80 | (opcode & 0x0F))); // FIN + opcode

    const quint64 len = static_cast<quint64>(payload.size());
    if (len < 126) {
        frame.append(static_cast<char>(0x80 | len)); // MASK bit set
    } else if (len <= 0xFFFF) {
        frame.append(static_cast<char>(0x80 | 126));
        quint16 beLen = qToBigEndian(static_cast<quint16>(len));
        frame.append(reinterpret_cast<const char *>(&beLen), 2);
    } else {
        frame.append(static_cast<char>(0x80 | 127));
        quint64 beLen = qToBigEndian(len);
        frame.append(reinterpret_cast<const char *>(&beLen), 8);
    }

    quint32 mask = QRandomGenerator::global()->generate();
    const char *maskBytes = reinterpret_cast<const char *>(&mask);
    frame.append(maskBytes, 4);

    QByteArray masked(payload.size(), Qt::Uninitialized);
    for (int i = 0; i < payload.size(); ++i) {
        masked[i] = static_cast<char>(payload[i] ^ maskBytes[i % 4]);
    }
    frame.append(masked);
    return frame;
}

} // namespace

CloudLinkProvider::CloudLinkProvider(bool disabled)
    : m_disabled(disabled)
{
    m_reconnectTimer.setSingleShot(true);
    m_reconnectTimer.setInterval(5000);
    connect(&m_reconnectTimer, &QTimer::timeout, this, &CloudLinkProvider::reconnect);

    m_pingTimer.setInterval(25000);
    connect(&m_pingTimer, &QTimer::timeout, this, [this]() {
        if (m_handshakeDone && m_socket && m_socket->state() == QAbstractSocket::ConnectedState) {
            sendWebSocketText(QByteArrayLiteral("{\"type\":\"ping\"}"));
        }
    });
}

CloudLinkProvider::~CloudLinkProvider()
{
    onStop();
}

void CloudLinkProvider::enable()
{
    m_disabled = false;
    onStart();
}

void CloudLinkProvider::disable()
{
    m_disabled = true;
    onStop();
}

void CloudLinkProvider::onStart()
{
    if (m_disabled) {
        return;
    }
    reconnect();
}

void CloudLinkProvider::onStop()
{
    m_reconnectTimer.stop();
    m_pingTimer.stop();
    teardownSocket();
    const auto links = m_links.values();
    m_links.clear();
    for (CloudDeviceLink *link : links) {
        link->deleteLater();
    }
}

void CloudLinkProvider::onNetworkChange()
{
    if (m_disabled) {
        return;
    }
    teardownSocket();
    reconnect();
}

void CloudLinkProvider::onLinkDestroyed(const QString &deviceId, DeviceLink *oldPtr)
{
    auto it = m_links.find(deviceId);
    if (it != m_links.end() && it.value() == oldPtr) {
        m_links.erase(it);
    }
}

void CloudLinkProvider::teardownSocket()
{
    m_handshakeDone = false;
    m_readBuffer.clear();
    m_wsFragmentBuffer.clear();
    if (m_socket) {
        m_socket->disconnect(this);
        m_socket->abort();
        m_socket->deleteLater();
        m_socket = nullptr;
    }
}

void CloudLinkProvider::reconnect()
{
    if (m_disabled) {
        return;
    }

    const QString serverUrl = KdeConnectConfig::instance().cloudServerUrl().trimmed();
    const QString roomToken = KdeConnectConfig::instance().cloudRoomToken().trimmed();
    if (serverUrl.isEmpty() || roomToken.isEmpty()) {
        return;
    }

    const QUrl url(serverUrl);
    if (!url.isValid() || url.host().isEmpty()) {
        qCWarning(KDECONNECT_CORE) << "CloudLinkProvider: invalid server URL" << serverUrl;
        return;
    }

    teardownSocket();
    m_activeUrl = serverUrl;

    m_socket = new QSslSocket(this);
    connect(m_socket, &QAbstractSocket::connected, this, &CloudLinkProvider::onSocketConnected);
    connect(m_socket, &QSslSocket::encrypted, this, &CloudLinkProvider::onSocketConnected);
    connect(m_socket, &QIODevice::readyRead, this, &CloudLinkProvider::onSocketReadyRead);
    connect(m_socket, &QAbstractSocket::disconnected, this, &CloudLinkProvider::onSocketDisconnected);
    connect(m_socket, &QAbstractSocket::errorOccurred, this, [this](QAbstractSocket::SocketError) {
        if (m_socket) {
            qCDebug(KDECONNECT_CORE) << "CloudLinkProvider socket error:" << m_socket->errorString();
        }
        onSocketDisconnected();
    });

    const bool useTls = (url.scheme().compare(QStringLiteral("wss"), Qt::CaseInsensitive) == 0);
    const quint16 port = static_cast<quint16>(url.port(useTls ? 443 : 8716));
    if (useTls) {
        m_socket->connectToHostEncrypted(url.host(), port);
    } else {
        m_socket->connectToHost(url.host(), port);
    }
}

void CloudLinkProvider::onSocketConnected()
{
    if (!m_socket || m_handshakeDone) {
        return;
    }
    const QUrl url(m_activeUrl);
    const bool useTls = (url.scheme().compare(QStringLiteral("wss"), Qt::CaseInsensitive) == 0);
    if (useTls && !m_socket->isEncrypted()) {
        return; // Wait for encrypted()
    }

    const QString path = url.path().isEmpty() ? QStringLiteral("/") : url.path();
    const QString query = url.hasQuery() ? (QLatin1Char('?') + url.query()) : QString();
    QByteArray nonce(16, Qt::Uninitialized);
    for (int i = 0; i < 16; ++i) {
        nonce[i] = static_cast<char>(QRandomGenerator::global()->bounded(256));
    }
    const QByteArray wsKey = nonce.toBase64();

    QByteArray req;
    req += "GET " + (path + query).toUtf8() + " HTTP/1.1\r\n";
    req += "Host: " + url.host().toUtf8() + ":" + QByteArray::number(url.port(useTls ? 443 : 8716)) + "\r\n";
    req += "Upgrade: websocket\r\n";
    req += "Connection: Upgrade\r\n";
    req += "Sec-WebSocket-Key: " + wsKey + "\r\n";
    req += "Sec-WebSocket-Version: 13\r\n\r\n";
    m_socket->write(req);
}

void CloudLinkProvider::onSocketReadyRead()
{
    if (!m_socket) {
        return;
    }
    m_readBuffer.append(m_socket->readAll());

    if (!m_handshakeDone) {
        const int headerEnd = m_readBuffer.indexOf("\r\n\r\n");
        if (headerEnd < 0) {
            return;
        }
        const QByteArray header = m_readBuffer.left(headerEnd);
        m_readBuffer.remove(0, headerEnd + 4);
        if (!header.startsWith("HTTP/1.1 101")) {
            qCWarning(KDECONNECT_CORE) << "CloudLinkProvider: WebSocket upgrade failed:" << header.split('\n').value(0);
            onSocketDisconnected();
            return;
        }
        m_handshakeDone = true;
        m_pingTimer.start();
        sendHello();
    }

    // Parse RFC 6455 frames
    while (m_readBuffer.size() >= 2) {
        const quint8 b0 = static_cast<quint8>(m_readBuffer[0]);
        const quint8 b1 = static_cast<quint8>(m_readBuffer[1]);
        const bool fin = (b0 & 0x80) != 0;
        const quint8 opcode = b0 & 0x0F;
        const bool masked = (b1 & 0x80) != 0;
        quint64 payloadLen = b1 & 0x7F;
        int offset = 2;

        if (payloadLen == 126) {
            if (m_readBuffer.size() < offset + 2) return;
            quint16 beLen = 0;
            memcpy(&beLen, m_readBuffer.constData() + offset, 2);
            payloadLen = qFromBigEndian(beLen);
            offset += 2;
        } else if (payloadLen == 127) {
            if (m_readBuffer.size() < offset + 8) return;
            quint64 beLen = 0;
            memcpy(&beLen, m_readBuffer.constData() + offset, 8);
            payloadLen = qFromBigEndian(beLen);
            offset += 8;
        }

        if (masked) {
            offset += 4;
        }
        if (static_cast<quint64>(m_readBuffer.size()) < static_cast<quint64>(offset) + payloadLen) {
            return;
        }

        const QByteArray payload = m_readBuffer.mid(offset, static_cast<int>(payloadLen));
        m_readBuffer.remove(0, offset + static_cast<int>(payloadLen));

        if (opcode == 0x8) { // Close
            onSocketDisconnected();
            return;
        } else if (opcode == 0x9) { // Ping -> Pong
            if (m_socket) {
                m_socket->write(buildWebSocketFrame(0xA, payload));
            }
        } else if (opcode == 0x1 || opcode == 0x0) { // Text or Continuation
            m_wsFragmentBuffer.append(payload);
            if (fin) {
                const QByteArray complete = m_wsFragmentBuffer;
                m_wsFragmentBuffer.clear();
                handleServerMessage(complete);
            }
        }
    }
}

void CloudLinkProvider::onSocketDisconnected()
{
    m_pingTimer.stop();
    teardownSocket();
    const auto links = m_links.values();
    m_links.clear();
    for (CloudDeviceLink *link : links) {
        link->deleteLater();
    }
    if (!m_disabled && !m_reconnectTimer.isActive()) {
        m_reconnectTimer.start();
    }
}

void CloudLinkProvider::sendWebSocketText(const QByteArray &utf8)
{
    if (m_socket && m_handshakeDone && m_socket->state() == QAbstractSocket::ConnectedState) {
        m_socket->write(buildWebSocketFrame(0x1, utf8));
    }
}

void CloudLinkProvider::sendHello()
{
    KdeConnectConfig &cfg = KdeConnectConfig::instance();
    DeviceInfo myInfo = cfg.deviceInfo();
    NetworkPacket identity = myInfo.toIdentityPacket();
    identity.set(QStringLiteral("certificate"), QString::fromLatin1(cfg.certificate().toPem()));

    const QJsonDocument identityDoc = QJsonDocument::fromJson(identity.serialize());
    QJsonObject hello;
    hello.insert(QStringLiteral("type"), QStringLiteral("hello"));
    hello.insert(QStringLiteral("roomToken"), cfg.cloudRoomToken().trimmed());
    hello.insert(QStringLiteral("deviceId"), cfg.deviceId());
    hello.insert(QStringLiteral("identity"), identityDoc.object());

    sendWebSocketText(QJsonDocument(hello).toJson(QJsonDocument::Compact));
}

void CloudLinkProvider::handleServerMessage(const QByteArray &utf8)
{
    const QJsonDocument doc = QJsonDocument::fromJson(utf8);
    if (!doc.isObject()) {
        return;
    }
    const QJsonObject obj = doc.object();
    const QString type = obj.value(QStringLiteral("type")).toString();

    if (type == QStringLiteral("peer_online")) {
        const QString peerId = obj.value(QStringLiteral("deviceId")).toString();
        const QJsonObject identityObj = obj.value(QStringLiteral("identity")).toObject();
        if (peerId.isEmpty() || peerId == KdeConnectConfig::instance().deviceId()) {
            return;
        }
        const QByteArray identityBytes = QJsonDocument(identityObj).toJson(QJsonDocument::Compact) + '\n';
        NetworkPacket np;
        if (!NetworkPacket::unserialize(identityBytes, &np)) {
            return;
        }
        const QString pemStr = identityObj.value(QStringLiteral("certificate")).toString();
        const QSslCertificate cert(pemStr.toUtf8(), QSsl::Pem);
        if (cert.isNull()) {
            qCWarning(KDECONNECT_CORE) << "CloudLinkProvider: missing/invalid certificate for peer" << peerId;
            return;
        }
        const DeviceInfo info = DeviceInfo::FromIdentityPacketAndCert(np, cert);
        if (auto *existing = m_links.take(peerId)) {
            existing->deleteLater();
        }
        auto *link = new CloudDeviceLink(info, this, m_activeUrl);
        m_links.insert(peerId, link);
        Q_EMIT connectionReceived(link);
    } else if (type == QStringLiteral("peer_offline")) {
        const QString peerId = obj.value(QStringLiteral("deviceId")).toString();
        if (auto *existing = m_links.take(peerId)) {
            existing->deleteLater();
        }
    } else if (type == QStringLiteral("packet")) {
        const QString fromId = obj.value(QStringLiteral("from")).toString();
        CloudDeviceLink *link = m_links.value(fromId, nullptr);
        if (!link) {
            return;
        }
        const QJsonObject payloadObj = obj.value(QStringLiteral("payload")).toObject();
        const QByteArray packetBytes = QJsonDocument(payloadObj).toJson(QJsonDocument::Compact) + '\n';
        NetworkPacket np;
        if (NetworkPacket::unserialize(packetBytes, &np)) {
            link->deliverPacket(np);
        }
    }
}

bool CloudLinkProvider::sendPacketToDevice(const QString &deviceId, NetworkPacket &np)
{
    if (!m_handshakeDone || !m_socket || m_socket->state() != QAbstractSocket::ConnectedState) {
        return false;
    }
    const QJsonDocument payloadDoc = QJsonDocument::fromJson(np.serialize());
    if (!payloadDoc.isObject()) {
        return false;
    }
    QJsonObject frame;
    frame.insert(QStringLiteral("type"), QStringLiteral("packet"));
    frame.insert(QStringLiteral("to"), deviceId);
    frame.insert(QStringLiteral("payload"), payloadDoc.object());
    sendWebSocketText(QJsonDocument(frame).toJson(QJsonDocument::Compact));
    return true;
}

#include "moc_cloudlinkprovider.cpp"
