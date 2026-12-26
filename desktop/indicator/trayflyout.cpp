/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "trayflyout.h"

#include <QApplication>
#include <QCursor>
#include <QDragEnterEvent>
#include <QDropEvent>
#include <QEvent>
#include <QFileDialog>
#include <QFontMetrics>
#include <QGraphicsDropShadowEffect>
#include <QGridLayout>
#include <QGuiApplication>
#include <QHBoxLayout>
#include <QIcon>
#include <QKeyEvent>
#include <QLabel>
#include <QMimeData>
#include <QPainter>
#include <QPixmap>
#include <QPushButton>
#include <QScreen>
#include <QToolButton>
#include <QUrl>

#include <KLocalizedString>

#include "dbusinterfaces/dbusinterfaces.h"
#include "models/devicesmodel.h"
#include "openconfig.h"

namespace
{
QPixmap tintedSvgPixmap(const QString &qrcPath, const QColor &color, int size)
{
    const qreal dpr = qApp ? qApp->devicePixelRatio() : 1.0;
    const int px = qRound(size * dpr);
    QIcon icon(qrcPath);
    QPixmap src = icon.pixmap(QSize(size, size), dpr);
    if (src.isNull()) {
        return QPixmap();
    }
    QPixmap out(src.size());
    out.setDevicePixelRatio(src.devicePixelRatio());
    out.fill(Qt::transparent);
    QPainter p(&out);
    p.drawPixmap(0, 0, src);
    p.setCompositionMode(QPainter::CompositionMode_SourceIn);
    p.fillRect(out.rect(), color);
    p.end();
    Q_UNUSED(px);
    return out;
}

QIcon tintedSvgIcon(const QString &qrcPath, const QColor &color, int size)
{
    return QIcon(tintedSvgPixmap(qrcPath, color, size));
}

QString deviceIconResource(const QString &iconName)
{
    if (iconName.contains(QStringLiteral("laptop"), Qt::CaseInsensitive)) {
        return QStringLiteral(":/icons/kdeconnect/ui/laptop.svg");
    }
    if (iconName.contains(QStringLiteral("desktop"), Qt::CaseInsensitive) || iconName.contains(QStringLiteral("computer"), Qt::CaseInsensitive)) {
        return QStringLiteral(":/icons/kdeconnect/ui/desktop.svg");
    }
    return QStringLiteral(":/icons/kdeconnect/ui/phone.svg");
}

class DropDeviceTile : public QFrame
{
    Q_OBJECT
public:
    DropDeviceTile(const QString &deviceId, bool isDark, QWidget *parent = nullptr)
        : QFrame(parent)
        , m_deviceId(deviceId)
        , m_isDark(isDark)
    {
        setAcceptDrops(true);
        setObjectName(QStringLiteral("bentoTile"));
        updateStyle(false);
    }

Q_SIGNALS:
    void filesDropped(const QString &deviceId, const QStringList &urls);

protected:
    void dragEnterEvent(QDragEnterEvent *event) override
    {
        if (event->mimeData()->hasUrls()) {
            event->acceptProposedAction();
            updateStyle(true);
        }
    }

    void dragLeaveEvent(QDragLeaveEvent *) override
    {
        updateStyle(false);
    }

    void dropEvent(QDropEvent *event) override
    {
        updateStyle(false);
        if (!event->mimeData()->hasUrls()) {
            return;
        }
        QStringList urls;
        for (const QUrl &url : event->mimeData()->urls()) {
            urls.append(url.toString());
        }
        if (!urls.isEmpty()) {
            event->acceptProposedAction();
            Q_EMIT filesDropped(m_deviceId, urls);
        }
    }

private:
    void updateStyle(bool dragActive)
    {
        const QString bg = m_isDark ? QStringLiteral("#242427") : QStringLiteral("#F7F4EC");
        const QString border = dragActive
            ? (m_isDark ? QStringLiteral("#3EC499") : QStringLiteral("#2E9B77"))
            : (m_isDark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.07)"));
        const int bw = dragActive ? 2 : 1;
        setStyleSheet(QStringLiteral(
            "QFrame#bentoTile { background-color: %1; border: %2px solid %3; border-radius: 18px; }")
                          .arg(bg)
                          .arg(bw)
                          .arg(border));
    }

    QString m_deviceId;
    bool m_isDark;
};

QWidget *makeLinkRow(const QString &qrcIcon, const QString &title, const QString &subtitle, bool active, bool isDark, QWidget *parent)
{
    auto *row = new QWidget(parent);
    auto *lay = new QHBoxLayout(row);
    lay->setContentsMargins(0, 0, 0, 0);
    lay->setSpacing(10);

    auto *badge = new QLabel(row);
    badge->setFixedSize(32, 32);
    badge->setAlignment(Qt::AlignCenter);
    const QString emerald = isDark ? QStringLiteral("#3EC499") : QStringLiteral("#2E9B77");
    const QString badgeBg = active
        ? emerald
        : (isDark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.08)"));
    badge->setStyleSheet(QStringLiteral("background-color: %1; border-radius: 16px;").arg(badgeBg));

    const QColor iconColor = active
        ? (isDark ? QColor(QStringLiteral("#07251B")) : QColor(Qt::white))
        : (isDark ? QColor(QStringLiteral("#9E9B95")) : QColor(QStringLiteral("#6A665E")));
    badge->setPixmap(tintedSvgPixmap(qrcIcon, iconColor, 16));
    lay->addWidget(badge);

    auto *textCol = new QVBoxLayout();
    textCol->setContentsMargins(0, 0, 0, 0);
    textCol->setSpacing(1);
    auto *t = new QLabel(title, row);
    t->setObjectName(QStringLiteral("tileTitle"));
    auto *s = new QLabel(subtitle, row);
    s->setObjectName(QStringLiteral("tileMeta"));
    textCol->addWidget(t);
    textCol->addWidget(s);
    lay->addLayout(textCol, 1);

    return row;
}
} // namespace

TrayFlyout::TrayFlyout(QAbstractItemModel *devicesModel, DaemonDbusInterface *daemonIface, QWidget *parent)
    : QWidget(parent, Qt::Popup | Qt::FramelessWindowHint | Qt::NoDropShadowWindowHint)
    , m_devicesModel(devicesModel)
    , m_daemonIface(daemonIface)
{
    setAttribute(Qt::WA_TranslucentBackground, true);
    setAttribute(Qt::WA_ShowWithoutActivating, false);
    setFixedWidth(404);

    auto *outerLayout = new QVBoxLayout(this);
    outerLayout->setContentsMargins(12, 12, 12, 12);

    m_cardContainer = new QWidget(this);
    m_cardContainer->setObjectName(QStringLiteral("flyoutShell"));
    m_cardContainer->setAttribute(Qt::WA_StyledBackground, true);

    auto *rootLayout = new QVBoxLayout(m_cardContainer);
    rootLayout->setContentsMargins(14, 14, 14, 14);
    rootLayout->setSpacing(10);

    auto *shadow = new QGraphicsDropShadowEffect(m_cardContainer);
    shadow->setBlurRadius(28);
    shadow->setOffset(0, 8);
    shadow->setColor(QColor(0, 0, 0, 95));
    m_cardContainer->setGraphicsEffect(shadow);

    m_cardsLayout = new QVBoxLayout();
    m_cardsLayout->setContentsMargins(0, 0, 0, 0);
    m_cardsLayout->setSpacing(10);
    rootLayout->addLayout(m_cardsLayout);

    outerLayout->addWidget(m_cardContainer);

    applyThemeStyle();
    rebuild();
}

bool TrayFlyout::isDarkMode() const
{
    return QGuiApplication::palette().color(QPalette::Window).lightnessF() < 0.5;
}

void TrayFlyout::applyThemeStyle()
{
    const bool dark = isDarkMode();
    const QString shellBg = dark ? QStringLiteral("rgba(22,22,24,246)") : QStringLiteral("rgba(236,231,221,246)");
    const QString shellBorder = dark ? QStringLiteral("rgba(255,255,255,0.14)") : QStringLiteral("rgba(0,0,0,0.09)");
    const QString tileBg = dark ? QStringLiteral("#242427") : QStringLiteral("#F7F4EC");
    const QString tileHover = dark ? QStringLiteral("#2E2E32") : QStringLiteral("#FFFFFF");
    const QString tilePressed = dark ? QStringLiteral("#36363B") : QStringLiteral("#E5DFD2");
    const QString tileBorder = dark ? QStringLiteral("rgba(255,255,255,0.09)") : QStringLiteral("rgba(0,0,0,0.07)");
    const QString fg = dark ? QStringLiteral("#F5F3EE") : QStringLiteral("#262421");
    const QString muted = dark ? QStringLiteral("#9E9B95") : QStringLiteral("#6A665E");
    const QString subtleBtn = dark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.07)");
    const QString accent = dark ? QStringLiteral("#3EC499") : QStringLiteral("#2E9B77");
    const QString accentHover = dark ? QStringLiteral("#4AD1A6") : QStringLiteral("#268666");
    const QString accentPressed = dark ? QStringLiteral("#2EAD84") : QStringLiteral("#1E7054");
    const QString accentFg = dark ? QStringLiteral("#07251B") : QStringLiteral("#FFFFFF");

    m_cardContainer->setStyleSheet(QStringLiteral(
        "QWidget#flyoutShell { background-color: %1; border: 1px solid %2; border-radius: 26px; font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; }"
        "QFrame#bentoTile { background-color: %3; border: 1px solid %5; border-radius: 18px; }"
        "QLabel { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background: transparent; }"
        "QLabel#tileTitle { color: %6; font-size: 13px; font-weight: 600; }"
        "QLabel#tileMeta { color: %7; font-size: 11px; }"
        "QLabel#deviceName { color: %6; font-size: 14px; font-weight: 600; }"
        "QPushButton#bentoAction { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %3; color: %6; border: 1px solid %5; border-radius: 18px; font-size: 13px; font-weight: 600; padding: 10px 14px; }"
        "QPushButton#bentoAction:hover { background-color: %4; border-color: %9; }"
        "QPushButton#bentoAction:pressed { background-color: %12; }"
        "QPushButton#bentoAction:disabled { color: %7; }"
        "QToolButton#squareTile { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %3; color: %6; border: 1px solid %5; border-radius: 18px; font-size: 12px; font-weight: 600; padding: 12px 8px; }"
        "QToolButton#squareTile:hover { background-color: %4; border-color: %9; }"
        "QToolButton#squareTile:pressed { background-color: %12; }"
        "QToolButton#squareTile:disabled { color: %7; }"
        "QPushButton#pillBtn { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %8; color: %6; border: none; border-radius: 16px; padding: 7px 14px; font-size: 12px; font-weight: 600; }"
        "QPushButton#pillBtn:hover { background-color: %4; }"
        "QPushButton#pillBtn:pressed { background-color: %12; }"
        "QPushButton#accentPill { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %9; color: %11; border: none; border-radius: 16px; padding: 8px 16px; font-size: 12px; font-weight: 700; }"
        "QPushButton#accentPill:hover { background-color: %10; }"
        "QPushButton#accentPill:pressed { background-color: %13; }")
                                       .arg(shellBg, shellBorder, tileBg, tileHover, tileBorder, fg, muted, subtleBtn, accent, accentHover, accentFg, tilePressed, accentPressed));
}

QWidget *TrayFlyout::createDeviceCard(DeviceDbusInterface *device, bool isDark)
{
    auto *tile = new DropDeviceTile(device->id(), isDark, m_cardContainer);
    connect(tile, &DropDeviceTile::filesDropped, this, [](const QString &deviceId, const QStringList &urls) {
        ShareDbusInterface shareIface(deviceId);
        shareIface.shareUrls(urls);
    });

    auto *row = new QHBoxLayout(tile);
    row->setContentsMargins(14, 12, 14, 12);
    row->setSpacing(10);

    const QColor emerald = isDark ? QColor(QStringLiteral("#3EC499")) : QColor(QStringLiteral("#2E9B77"));
    const QColor badgeFg = isDark ? QColor(QStringLiteral("#07251B")) : QColor(Qt::white);

    auto *avatar = new QLabel(tile);
    avatar->setFixedSize(38, 38);
    avatar->setAlignment(Qt::AlignCenter);
    avatar->setStyleSheet(QStringLiteral("background-color: %1; border-radius: 19px;").arg(emerald.name()));
    avatar->setPixmap(tintedSvgPixmap(deviceIconResource(device->iconName()), badgeFg, 20));
    row->addWidget(avatar);

    auto *info = new QVBoxLayout();
    info->setContentsMargins(0, 0, 0, 0);
    info->setSpacing(2);

    auto *name = new QLabel(tile);
    name->setObjectName(QStringLiteral("deviceName"));
    name->setText(name->fontMetrics().elidedText(device->name(), Qt::ElideRight, 175));
    name->setToolTip(device->name());
    info->addWidget(name);

    QString metaText = i18n("Drop files to send");
    BatteryDbusInterface batteryIface(device->id());
    if (batteryIface.isValid() && batteryIface.charge() >= 0) {
        metaText = i18n("%1% battery · Drop to send", batteryIface.charge());
    }
    auto *meta = new QLabel(metaText, tile);
    meta->setObjectName(QStringLiteral("tileMeta"));
    info->addWidget(meta);
    row->addLayout(info, 1);

    const QString devId = device->id();
    auto *openDevBtn = new QPushButton(i18n("Open"), tile);
    openDevBtn->setObjectName(QStringLiteral("pillBtn"));
    openDevBtn->setCursor(Qt::PointingHandCursor);
    connect(openDevBtn, &QPushButton::clicked, this, [this, devId]() {
        hide();
        OpenConfig oc;
        oc.openConfiguration(devId);
    });
    row->addWidget(openDevBtn);

    auto *ringBtn = new QPushButton(i18n("Ring"), tile);
    ringBtn->setObjectName(QStringLiteral("pillBtn"));
    ringBtn->setCursor(Qt::PointingHandCursor);
    connect(ringBtn, &QPushButton::clicked, this, [this, devId]() {
        FindMyPhoneDeviceDbusInterface iface(devId);
        iface.ring();
        hide();
    });
    row->addWidget(ringBtn);

    return tile;
}

void TrayFlyout::rebuild()
{
    if (!m_cardsLayout) {
        return;
    }

    while (QLayoutItem *item = m_cardsLayout->takeAt(0)) {
        if (QWidget *w = item->widget()) {
            w->deleteLater();
        }
        delete item;
    }

    const bool dark = isDarkMode();
    const QColor iconColor = dark ? QColor(QStringLiteral("#F5F3EE")) : QColor(QStringLiteral("#262421"));
    const QColor mutedColor = dark ? QColor(QStringLiteral("#9E9B95")) : QColor(QStringLiteral("#6A665E"));
    const QColor emerald = dark ? QColor(QStringLiteral("#3EC499")) : QColor(QStringLiteral("#2E9B77"));

    const int count = m_devicesModel ? m_devicesModel->rowCount() : 0;
    QString primaryDeviceId;
    if (count > 0) {
        QObject *obj = m_devicesModel->data(m_devicesModel->index(0, 0), DevicesModel::DeviceRole).value<QObject *>();
        if (auto *dev = qobject_cast<DeviceDbusInterface *>(obj)) {
            primaryDeviceId = dev->id();
        }
    }
    const bool hasDevice = !primaryDeviceId.isEmpty();

    bool cloudEnabled = false;
    bool cloudConfigured = false;
    if (m_daemonIface && m_daemonIface->isValid()) {
        cloudConfigured = !m_daemonIface->cloudServerUrl().value().trimmed().isEmpty();
        const QStringList providers = m_daemonIface->linkProviders().value();
        for (const QString &p : providers) {
            const QStringList parts = p.split(QLatin1Char('|'));
            if (parts.size() >= 3 && parts[1] == QStringLiteral("cloud")) {
                cloudEnabled = (parts[2] == QStringLiteral("enabled"));
                break;
            }
        }
    }
    const bool cloudActive = cloudEnabled && cloudConfigured;

    // Header pill: Sync • Nearby Beam status
    auto *headerRow = new QHBoxLayout();
    headerRow->setContentsMargins(4, 2, 4, 2);
    headerRow->setSpacing(8);

    auto *logoLbl = new QLabel(m_cardContainer);
    logoLbl->setFixedSize(22, 22);
    logoLbl->setPixmap(QIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg")).pixmap(22, 22));
    headerRow->addWidget(logoLbl);

    auto *brandLbl = new QLabel(i18n("Sync · Nearby Beam"), m_cardContainer);
    brandLbl->setObjectName(QStringLiteral("tileTitle"));
    headerRow->addWidget(brandLbl, 1);

    auto *statusBadge = new QLabel(hasDevice ? i18n("%1 Connected", count) : i18n("Scanning"), m_cardContainer);
    statusBadge->setStyleSheet(QStringLiteral(
        "background-color: %1; color: %2; border-radius: 10px; padding: 3px 10px; font-size: 11px; font-weight: 700;")
                                   .arg(hasDevice ? QStringLiteral("rgba(46,155,119,0.20)") : QStringLiteral("rgba(244,180,26,0.20)"))
                                   .arg(hasDevice ? emerald.name() : QStringLiteral("#D98200")));
    headerRow->addWidget(statusBadge);

    auto *headerWidget = new QWidget(m_cardContainer);
    headerWidget->setLayout(headerRow);
    m_cardsLayout->addWidget(headerWidget);

    // Top Bento Grid: Left tall connectivity tile | Right stacked action tiles
    auto *bento = new QGridLayout();
    bento->setContentsMargins(0, 0, 0, 0);
    bento->setSpacing(10);

    auto *linksTile = new QFrame(m_cardContainer);
    linksTile->setObjectName(QStringLiteral("bentoTile"));
    auto *linksCol = new QVBoxLayout(linksTile);
    linksCol->setContentsMargins(14, 14, 14, 14);
    linksCol->setSpacing(12);
    linksCol->addWidget(makeLinkRow(QStringLiteral(":/icons/kdeconnect/ui/wifi.svg"), i18n("Wi-Fi"), hasDevice ? i18n("Local priority") : i18n("Searching"), hasDevice, dark, linksTile));
    linksCol->addWidget(makeLinkRow(QStringLiteral(":/icons/kdeconnect/ui/bluetooth.svg"), i18n("Bluetooth"), hasDevice ? i18n("Nearby ready") : i18n("Standby"), hasDevice, dark, linksTile));
    linksCol->addWidget(makeLinkRow(QStringLiteral(":/icons/kdeconnect/ui/cloud.svg"), i18n("Cloud Relay"), cloudActive ? i18n("Auto-bridge") : i18n("Standby"), cloudActive, dark, linksTile));
    bento->addWidget(linksTile, 0, 0, 2, 1);

    // Top-right wide tile: Send File
    auto *sendTile = new QPushButton(i18n("Send File"), m_cardContainer);
    sendTile->setObjectName(QStringLiteral("bentoAction"));
    sendTile->setIcon(tintedSvgIcon(QStringLiteral(":/icons/kdeconnect/ui/send-file.svg"), hasDevice ? emerald : mutedColor, 18));
    sendTile->setIconSize(QSize(18, 18));
    sendTile->setMinimumHeight(58);
    sendTile->setCursor(Qt::PointingHandCursor);
    sendTile->setEnabled(hasDevice);
    connect(sendTile, &QPushButton::clicked, this, [this, primaryDeviceId]() {
        hide();
        const QList<QUrl> urls = QFileDialog::getOpenFileUrls(nullptr, i18n("Send files"));
        if (urls.isEmpty() || primaryDeviceId.isEmpty()) {
            return;
        }
        QStringList urlStrings;
        for (const QUrl &u : urls) {
            urlStrings.append(u.toString());
        }
        ShareDbusInterface iface(primaryDeviceId);
        iface.shareUrls(urlStrings);
    });
    bento->addWidget(sendTile, 0, 1, 1, 2);

    // Bottom-right square tiles: Clipboard & Screen Mirror
    auto *clipTile = new QToolButton(m_cardContainer);
    clipTile->setObjectName(QStringLiteral("squareTile"));
    clipTile->setText(i18n("Clipboard"));
    clipTile->setIcon(tintedSvgIcon(QStringLiteral(":/icons/kdeconnect/ui/clipboard.svg"), hasDevice ? iconColor : mutedColor, 20));
    clipTile->setIconSize(QSize(20, 20));
    clipTile->setToolButtonStyle(Qt::ToolButtonTextUnderIcon);
    clipTile->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
    clipTile->setMinimumHeight(80);
    clipTile->setCursor(Qt::PointingHandCursor);
    clipTile->setEnabled(hasDevice);
    connect(clipTile, &QToolButton::clicked, this, [this, primaryDeviceId]() {
        if (!primaryDeviceId.isEmpty()) {
            ClipboardDbusInterface iface(primaryDeviceId);
            iface.sendClipboard();
        }
        hide();
    });
    bento->addWidget(clipTile, 1, 1, 1, 1);

    auto *mirrorTile = new QToolButton(m_cardContainer);
    mirrorTile->setObjectName(QStringLiteral("squareTile"));
    mirrorTile->setText(i18n("Mirror"));
    mirrorTile->setIcon(tintedSvgIcon(QStringLiteral(":/icons/kdeconnect/ui/mirror.svg"), hasDevice ? iconColor : mutedColor, 20));
    mirrorTile->setIconSize(QSize(20, 20));
    mirrorTile->setToolButtonStyle(Qt::ToolButtonTextUnderIcon);
    mirrorTile->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
    mirrorTile->setMinimumHeight(80);
    mirrorTile->setCursor(Qt::PointingHandCursor);
    mirrorTile->setEnabled(hasDevice);
    connect(mirrorTile, &QToolButton::clicked, this, [this, primaryDeviceId]() {
        if (!primaryDeviceId.isEmpty()) {
            DeviceDbusInterface dev(primaryDeviceId);
            dev.pluginCall(QStringLiteral("screenmirror"), QStringLiteral("startMirror"));
        }
        hide();
    });
    bento->addWidget(mirrorTile, 1, 2, 1, 1);

    bento->setColumnStretch(0, 11);
    bento->setColumnStretch(1, 7);
    bento->setColumnStretch(2, 7);

    auto *bentoWidget = new QWidget(m_cardContainer);
    bentoWidget->setLayout(bento);
    m_cardsLayout->addWidget(bentoWidget);

    // Pairing requests (if any)
    if (m_daemonIface) {
        const QStringList requests = m_daemonIface->pairingRequests();
        for (const QString &reqId : requests) {
            auto *dev = new DeviceDbusInterface(reqId, this);
            auto *card = new QFrame(m_cardContainer);
            card->setObjectName(QStringLiteral("bentoTile"));
            auto *row = new QHBoxLayout(card);
            row->setContentsMargins(14, 10, 12, 10);
            auto *label = new QLabel(i18n("Pair with %1?", dev->name()), card);
            label->setObjectName(QStringLiteral("tileTitle"));
            row->addWidget(label, 1);

            auto *accept = new QPushButton(i18n("Pair"), card);
            accept->setObjectName(QStringLiteral("accentPill"));
            accept->setCursor(Qt::PointingHandCursor);
            connect(accept, &QPushButton::clicked, this, [this, dev]() {
                dev->acceptPairing();
                rebuild();
            });
            row->addWidget(accept);

            auto *reject = new QPushButton(i18n("Decline"), card);
            reject->setObjectName(QStringLiteral("pillBtn"));
            reject->setCursor(Qt::PointingHandCursor);
            connect(reject, &QPushButton::clicked, this, [this, dev]() {
                dev->cancelPairing();
                rebuild();
            });
            row->addWidget(reject);

            dev->setParent(card);
            m_cardsLayout->addWidget(card);
        }
    }

    // Connected devices (drag-and-drop pills)
    if (count == 0) {
        auto *emptyCard = new QFrame(m_cardContainer);
        emptyCard->setObjectName(QStringLiteral("bentoTile"));
        auto *emptyLay = new QVBoxLayout(emptyCard);
        emptyLay->setContentsMargins(14, 16, 14, 16);
        auto *empty = new QLabel(i18n("No connected devices yet. Open Sync to scan or pair."), emptyCard);
        empty->setObjectName(QStringLiteral("tileMeta"));
        empty->setAlignment(Qt::AlignCenter);
        empty->setWordWrap(true);
        emptyLay->addWidget(empty);
        m_cardsLayout->addWidget(emptyCard);
    } else {
        for (int i = 0; i < count; ++i) {
            QObject *obj = m_devicesModel->data(m_devicesModel->index(i, 0), DevicesModel::DeviceRole).value<QObject *>();
            auto *device = qobject_cast<DeviceDbusInterface *>(obj);
            if (!device) {
                continue;
            }
            m_cardsLayout->addWidget(createDeviceCard(device, dark));
        }
    }

    // Footer bar
    auto *footer = new QHBoxLayout();
    footer->setContentsMargins(2, 2, 2, 0);
    footer->setSpacing(8);

    auto *openBtn = new QPushButton(i18n("Open Sync"), m_cardContainer);
    openBtn->setObjectName(QStringLiteral("accentPill"));
    openBtn->setCursor(Qt::PointingHandCursor);
    connect(openBtn, &QPushButton::clicked, this, [this]() {
        hide();
        openMainApp();
    });
    footer->addWidget(openBtn, 1);

    auto *quitBtn = new QPushButton(i18n("Quit"), m_cardContainer);
    quitBtn->setObjectName(QStringLiteral("pillBtn"));
    quitBtn->setCursor(Qt::PointingHandCursor);
    connect(quitBtn, &QPushButton::clicked, qApp, &QApplication::quit);
    footer->addWidget(quitBtn);

    auto *footerWidget = new QWidget(m_cardContainer);
    footerWidget->setLayout(footer);
    m_cardsLayout->addWidget(footerWidget);

    adjustSize();
}

void TrayFlyout::toggleAtTray(const QRect &trayGeometry)
{
    if (isVisible()) {
        hide();
        return;
    }

    applyThemeStyle();
    rebuild();

    QScreen *screen = nullptr;
    if (trayGeometry.isValid() && !trayGeometry.isEmpty()) {
        screen = QGuiApplication::screenAt(trayGeometry.center());
    }
    if (!screen) {
        screen = QGuiApplication::screenAt(QCursor::pos());
    }
    if (!screen) {
        screen = QGuiApplication::primaryScreen();
    }
    const QRect full = screen ? screen->geometry() : QRect(0, 0, 1920, 1080);
    const QRect avail = screen ? screen->availableGeometry() : full;

    int x = avail.right() - width() - 10;
    int y = avail.bottom() - height() - 10;

    // Respect top/left/right taskbar placement if not at bottom
    if (avail.top() > full.top() && (full.bottom() - avail.bottom()) < 10) {
        y = avail.top() + 10;
    } else if (avail.left() > full.left()) {
        x = avail.left() + 10;
    }

    if (trayGeometry.isValid() && !trayGeometry.isEmpty()) {
        x = qBound(avail.left() + 8, trayGeometry.center().x() - width() / 2, avail.right() - width() - 8);
    }

    move(x, y);
    show();
    raise();
    activateWindow();
}

void TrayFlyout::openMainApp()
{
    OpenConfig oc;
    oc.openConfiguration();
}

bool TrayFlyout::event(QEvent *event)
{
    if (event->type() == QEvent::ApplicationPaletteChange || event->type() == QEvent::PaletteChange) {
        applyThemeStyle();
        rebuild();
    }
    return QWidget::event(event);
}

void TrayFlyout::paintEvent(QPaintEvent *event)
{
    Q_UNUSED(event);
}

void TrayFlyout::keyPressEvent(QKeyEvent *event)
{
    if (event->key() == Qt::Key_Escape) {
        hide();
        return;
    }
    QWidget::keyPressEvent(event);
}

#include "trayflyout.moc"
