/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "trayflyout.h"

#include <QApplication>
#include <QDragEnterEvent>
#include <QDropEvent>
#include <QEvent>
#include <QFileDialog>
#include <QGraphicsDropShadowEffect>
#include <QGridLayout>
#include <QGuiApplication>
#include <QHBoxLayout>
#include <QIcon>
#include <QKeyEvent>
#include <QLabel>
#include <QMimeData>
#include <QPushButton>
#include <QScreen>
#include <QScrollArea>
#include <QToolButton>
#include <QUrl>

#include <KLocalizedString>

#include "dbusinterfaces/dbusinterfaces.h"
#include "models/devicesmodel.h"
#include "openconfig.h"

namespace
{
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
        const QString bg = m_isDark ? QStringLiteral("#262629") : QStringLiteral("#F7F4EC");
        const QString border = dragActive
            ? QStringLiteral("#2E9B77")
            : (m_isDark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.06)"));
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

QWidget *makeLinkRow(const QString &iconName, const QString &title, const QString &subtitle, bool active, bool isDark, QWidget *parent)
{
    auto *row = new QWidget(parent);
    auto *lay = new QHBoxLayout(row);
    lay->setContentsMargins(0, 0, 0, 0);
    lay->setSpacing(10);

    auto *badge = new QLabel(row);
    badge->setFixedSize(30, 30);
    badge->setAlignment(Qt::AlignCenter);
    const QString badgeBg = active
        ? QStringLiteral("#2E9B77")
        : (isDark ? QStringLiteral("rgba(255,255,255,0.12)") : QStringLiteral("rgba(0,0,0,0.10)"));
    badge->setStyleSheet(QStringLiteral("background-color: %1; border-radius: 15px;").arg(badgeBg));
    QIcon icon = QIcon::fromTheme(iconName);
    if (icon.isNull()) {
        icon = QIcon::fromTheme(QStringLiteral("network-server"));
    }
    if (icon.isNull()) {
        icon = QIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg"));
    }
    badge->setPixmap(icon.pixmap(16, 16));
    lay->addWidget(badge);

    auto *textCol = new QVBoxLayout();
    textCol->setContentsMargins(0, 0, 0, 0);
    textCol->setSpacing(0);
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
    setFixedWidth(346);

    auto *outerLayout = new QVBoxLayout(this);
    outerLayout->setContentsMargins(10, 10, 10, 10);

    m_cardContainer = new QWidget(this);
    m_cardContainer->setObjectName(QStringLiteral("flyoutShell"));

    auto *rootLayout = new QVBoxLayout(m_cardContainer);
    rootLayout->setContentsMargins(12, 12, 12, 12);
    rootLayout->setSpacing(10);

    auto *shadow = new QGraphicsDropShadowEffect(m_cardContainer);
    shadow->setBlurRadius(28);
    shadow->setOffset(0, 8);
    shadow->setColor(QColor(0, 0, 0, 85));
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
    const QString shellBg = dark ? QStringLiteral("rgba(28,28,30,242)") : QStringLiteral("rgba(235,231,222,240)");
    const QString shellBorder = dark ? QStringLiteral("rgba(255,255,255,0.14)") : QStringLiteral("rgba(0,0,0,0.08)");
    const QString tileBg = dark ? QStringLiteral("#262629") : QStringLiteral("#F7F4EC");
    const QString tileHover = dark ? QStringLiteral("#303034") : QStringLiteral("#FFFFFF");
    const QString tileBorder = dark ? QStringLiteral("rgba(255,255,255,0.09)") : QStringLiteral("rgba(0,0,0,0.05)");
    const QString fg = dark ? QStringLiteral("#F5F5F7") : QStringLiteral("#1D1D1F");
    const QString muted = dark ? QStringLiteral("#98989D") : QStringLiteral("#6E6E6A");
    const QString subtleBtn = dark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.07)");

    m_cardContainer->setStyleSheet(QStringLiteral(
        "QWidget#flyoutShell { background-color: %1; border: 1px solid %2; border-radius: 26px; font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; }"
        "QFrame#bentoTile { background-color: %3; border: 1px solid %5; border-radius: 18px; }"
        "QLabel { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; }"
        "QLabel#tileTitle { color: %6; font-size: 13px; font-weight: 600; }"
        "QLabel#tileMeta { color: %7; font-size: 11px; }"
        "QLabel#deviceName { color: %6; font-size: 14px; font-weight: 600; }"
        "QPushButton#bentoAction { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %3; color: %6; border: 1px solid %5; border-radius: 18px; font-size: 12px; font-weight: 600; padding: 10px; }"
        "QPushButton#bentoAction:hover { background-color: %4; }"
        "QPushButton#bentoAction:disabled { color: %7; }"
        "QToolButton#squareTile { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %3; color: %6; border: 1px solid %5; border-radius: 18px; font-size: 11px; font-weight: 600; padding: 10px 6px; }"
        "QToolButton#squareTile:hover { background-color: %4; }"
        "QToolButton#squareTile:disabled { color: %7; }"
        "QPushButton#pillBtn { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: %8; color: %6; border: none; border-radius: 16px; padding: 7px 14px; font-size: 12px; font-weight: 600; }"
        "QPushButton#pillBtn:hover { background-color: %4; }"
        "QPushButton#accentPill { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background-color: #2E9B77; color: #FFFFFF; border: none; border-radius: 16px; padding: 7px 16px; font-size: 12px; font-weight: 600; }"
        "QPushButton#accentPill:hover { background-color: #268666; }")
                                       .arg(shellBg, shellBorder, tileBg, tileHover, tileBorder, fg, muted, subtleBtn));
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

    auto *avatar = new QLabel(tile);
    avatar->setFixedSize(36, 36);
    avatar->setAlignment(Qt::AlignCenter);
    avatar->setStyleSheet(QStringLiteral("background-color: #2E9B77; border-radius: 18px;"));
    avatar->setPixmap(QIcon::fromTheme(QStringLiteral("smartphone")).pixmap(18, 18));
    row->addWidget(avatar);

    auto *info = new QVBoxLayout();
    info->setContentsMargins(0, 0, 0, 0);
    info->setSpacing(1);

    auto *name = new QLabel(device->name(), tile);
    name->setObjectName(QStringLiteral("deviceName"));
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
    const int count = m_devicesModel ? m_devicesModel->rowCount() : 0;
    QString primaryDeviceId;
    if (count > 0) {
        QObject *obj = m_devicesModel->data(m_devicesModel->index(0, 0), DevicesModel::DeviceRole).value<QObject *>();
        if (auto *dev = qobject_cast<DeviceDbusInterface *>(obj)) {
            primaryDeviceId = dev->id();
        }
    }
    const bool hasDevice = !primaryDeviceId.isEmpty();

    // Header pill: Sync • Nearby Beam status
    auto *headerRow = new QHBoxLayout();
    headerRow->setContentsMargins(4, 2, 4, 2);
    headerRow->setSpacing(8);

    auto *dot = new QLabel(m_cardContainer);
    dot->setFixedSize(9, 9);
    dot->setStyleSheet(QStringLiteral("background-color: %1; border-radius: 4px;")
                           .arg(hasDevice ? QStringLiteral("#2E9B77") : QStringLiteral("#E5A93C")));
    headerRow->addWidget(dot);

    auto *brandLbl = new QLabel(i18n("Sync • Nearby Beam"), m_cardContainer);
    brandLbl->setObjectName(QStringLiteral("tileTitle"));
    headerRow->addWidget(brandLbl, 1);

    auto *statusBadge = new QLabel(hasDevice ? i18n("%1 Connected", count) : i18n("Scanning"), m_cardContainer);
    statusBadge->setStyleSheet(QStringLiteral(
        "background-color: %1; color: %2; border-radius: 10px; padding: 3px 9px; font-size: 10px; font-weight: 700;")
                                   .arg(hasDevice ? QStringLiteral("rgba(46,155,119,0.18)") : QStringLiteral("rgba(229,169,60,0.18)"))
                                   .arg(hasDevice ? QStringLiteral("#2E9B77") : QStringLiteral("#E5A93C")));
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
    linksCol->addWidget(makeLinkRow(QStringLiteral("network-wireless"), i18n("Wi-Fi"), hasDevice ? i18n("Local priority") : i18n("Searching"), hasDevice, dark, linksTile));
    linksCol->addWidget(makeLinkRow(QStringLiteral("preferences-system-bluetooth"), i18n("Bluetooth"), hasDevice ? i18n("Nearby ready") : i18n("Standby"), hasDevice, dark, linksTile));
    linksCol->addWidget(makeLinkRow(QStringLiteral("cloud"), i18n("Cloud Relay"), i18n("Auto-bridge"), true, dark, linksTile));
    bento->addWidget(linksTile, 0, 0, 2, 1);

    // Top-right wide tile: Send File
    auto *sendTile = new QPushButton(i18n("Send File"), m_cardContainer);
    sendTile->setObjectName(QStringLiteral("bentoAction"));
    sendTile->setIcon(QIcon::fromTheme(QStringLiteral("document-share")));
    sendTile->setIconSize(QSize(20, 20));
    sendTile->setMinimumHeight(64);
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
    clipTile->setIcon(QIcon::fromTheme(QStringLiteral("klipper")));
    clipTile->setIconSize(QSize(22, 22));
    clipTile->setToolButtonStyle(Qt::ToolButtonTextUnderIcon);
    clipTile->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Preferred);
    clipTile->setMinimumHeight(74);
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
    mirrorTile->setText(i18n("Screen\nMirroring"));
    mirrorTile->setIcon(QIcon::fromTheme(QStringLiteral("video-display")));
    mirrorTile->setIconSize(QSize(22, 22));
    mirrorTile->setToolButtonStyle(Qt::ToolButtonTextUnderIcon);
    mirrorTile->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Preferred);
    mirrorTile->setMinimumHeight(74);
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

    bento->setColumnStretch(0, 10);
    bento->setColumnStretch(1, 5);
    bento->setColumnStretch(2, 5);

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
            connect(accept, &QPushButton::clicked, dev, &DeviceDbusInterface::acceptPairing);
            row->addWidget(accept);

            auto *reject = new QPushButton(i18n("Decline"), card);
            reject->setObjectName(QStringLiteral("pillBtn"));
            connect(reject, &QPushButton::clicked, dev, &DeviceDbusInterface::cancelPairing);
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
        emptyLay->setContentsMargins(14, 14, 14, 14);
        auto *empty = new QLabel(i18n("No connected devices yet. Open Sync to pair."), emptyCard);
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
    if (trayGeometry.isValid()) {
        screen = QGuiApplication::screenAt(trayGeometry.center());
    }
    if (!screen) {
        screen = QGuiApplication::primaryScreen();
    }
    const QRect avail = screen ? screen->availableGeometry() : QRect(0, 0, 1920, 1080);

    int x = avail.right() - width() - 12;
    int y = avail.bottom() - height() - 12;
    if (trayGeometry.isValid()) {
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
