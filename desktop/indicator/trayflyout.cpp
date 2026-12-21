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
#include <QGuiApplication>
#include <QHBoxLayout>
#include <QIcon>
#include <QKeyEvent>
#include <QLabel>
#include <QMimeData>
#include <QPainter>
#include <QPainterPath>
#include <QPushButton>
#include <QScreen>
#include <QScrollArea>
#include <QUrl>

#include <KLocalizedString>

#include "dbusinterfaces/dbusinterfaces.h"
#include "models/devicesmodel.h"
#include "openconfig.h"

namespace
{
class DropDeviceCard : public QFrame
{
    Q_OBJECT
public:
    DropDeviceCard(const QString &deviceId, bool isDark, QWidget *parent = nullptr)
        : QFrame(parent)
        , m_deviceId(deviceId)
        , m_isDark(isDark)
    {
        setAcceptDrops(true);
        setObjectName(QStringLiteral("deviceCard"));
        updateCardStyle(false);
    }

Q_SIGNALS:
    void filesDropped(const QString &deviceId, const QStringList &urls);

protected:
    void dragEnterEvent(QDragEnterEvent *event) override
    {
        if (event->mimeData()->hasUrls()) {
            event->acceptProposedAction();
            updateCardStyle(true);
        }
    }

    void dragLeaveEvent(QDragLeaveEvent *) override
    {
        updateCardStyle(false);
    }

    void dropEvent(QDropEvent *event) override
    {
        updateCardStyle(false);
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
    void updateCardStyle(bool dragActive)
    {
        const QString bg = m_isDark ? QStringLiteral("#252528") : QStringLiteral("#FFFFFF");
        const QString border = dragActive
            ? QStringLiteral("#2E9B77")
            : (m_isDark ? QStringLiteral("rgba(255,255,255,0.09)") : QStringLiteral("rgba(0,0,0,0.08)"));
        const int bw = dragActive ? 2 : 1;
        setStyleSheet(QStringLiteral(
            "QFrame#deviceCard { background-color: %1; border: %2px solid %3; border-radius: 14px; }")
                          .arg(bg)
                          .arg(bw)
                          .arg(border));
    }

    QString m_deviceId;
    bool m_isDark;
};
} // namespace

TrayFlyout::TrayFlyout(QAbstractItemModel *devicesModel, DaemonDbusInterface *daemonIface, QWidget *parent)
    : QWidget(parent, Qt::Popup | Qt::FramelessWindowHint | Qt::NoDropShadowWindowHint)
    , m_devicesModel(devicesModel)
    , m_daemonIface(daemonIface)
{
    setAttribute(Qt::WA_TranslucentBackground, true);
    setAttribute(Qt::WA_ShowWithoutActivating, false);
    setFixedWidth(340);

    auto *outerLayout = new QVBoxLayout(this);
    outerLayout->setContentsMargins(10, 10, 10, 10);

    m_cardContainer = new QWidget(this);
    m_cardContainer->setObjectName(QStringLiteral("flyoutRoot"));
    auto *rootLayout = new QVBoxLayout(m_cardContainer);
    rootLayout->setContentsMargins(14, 14, 14, 12);
    rootLayout->setSpacing(10);

    auto *shadow = new QGraphicsDropShadowEffect(m_cardContainer);
    shadow->setBlurRadius(22);
    shadow->setOffset(0, 6);
    shadow->setColor(QColor(0, 0, 0, 75));
    m_cardContainer->setGraphicsEffect(shadow);

    // Header
    auto *header = new QHBoxLayout();
    header->setSpacing(8);
    auto *iconLabel = new QLabel(m_cardContainer);
    iconLabel->setPixmap(QIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg")).pixmap(22, 22));
    header->addWidget(iconLabel);

    auto *titleLabel = new QLabel(QStringLiteral("Sync"), m_cardContainer);
    titleLabel->setObjectName(QStringLiteral("flyoutTitle"));
    header->addWidget(titleLabel, 1);

    auto *openBtn = new QPushButton(i18n("Open App"), m_cardContainer);
    openBtn->setObjectName(QStringLiteral("subtleBtn"));
    openBtn->setCursor(Qt::PointingHandCursor);
    connect(openBtn, &QPushButton::clicked, this, [this]() {
        hide();
        openMainApp();
    });
    header->addWidget(openBtn);
    rootLayout->addLayout(header);

    // Scrollable device cards
    auto *scroll = new QScrollArea(m_cardContainer);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setHorizontalScrollBarPolicy(Qt::ScrollBarAlwaysOff);
    scroll->setMaximumHeight(320);
    scroll->setStyleSheet(QStringLiteral("QScrollArea { background: transparent; } QScrollArea > QWidget > QWidget { background: transparent; }"));

    auto *cardsHost = new QWidget(scroll);
    m_cardsLayout = new QVBoxLayout(cardsHost);
    m_cardsLayout->setContentsMargins(0, 0, 0, 0);
    m_cardsLayout->setSpacing(8);
    scroll->setWidget(cardsHost);
    rootLayout->addWidget(scroll);

    // Footer
    auto *footer = new QHBoxLayout();
    footer->setSpacing(6);
    auto *hintLabel = new QLabel(i18n("Drop a file onto any device"), m_cardContainer);
    hintLabel->setObjectName(QStringLiteral("flyoutHint"));
    footer->addWidget(hintLabel, 1);

    auto *quitBtn = new QPushButton(i18n("Quit"), m_cardContainer);
    quitBtn->setObjectName(QStringLiteral("ghostBtn"));
    quitBtn->setCursor(Qt::PointingHandCursor);
    connect(quitBtn, &QPushButton::clicked, qApp, &QApplication::quit);
    footer->addWidget(quitBtn);
    rootLayout->addLayout(footer);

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
    const QString bg = dark ? QStringLiteral("#1C1C1E") : QStringLiteral("#F5F5F7");
    const QString border = dark ? QStringLiteral("rgba(255,255,255,0.12)") : QStringLiteral("rgba(0,0,0,0.10)");
    const QString fg = dark ? QStringLiteral("#F5F5F7") : QStringLiteral("#1D1D1F");
    const QString muted = dark ? QStringLiteral("#98989D") : QStringLiteral("#6E6E73");
    const QString subtleBg = dark ? QStringLiteral("rgba(255,255,255,0.09)") : QStringLiteral("rgba(0,0,0,0.06)");
    const QString subtleHover = dark ? QStringLiteral("rgba(255,255,255,0.15)") : QStringLiteral("rgba(0,0,0,0.10)");

    m_cardContainer->setStyleSheet(QStringLiteral(
        "QWidget#flyoutRoot { background-color: %1; border: 1px solid %2; border-radius: 18px; }"
        "QLabel#flyoutTitle { color: %3; font-size: 15px; font-weight: 600; }"
        "QLabel#flyoutHint { color: %4; font-size: 11px; }"
        "QLabel#deviceName { color: %3; font-size: 13px; font-weight: 600; }"
        "QLabel#deviceMeta { color: %4; font-size: 11px; }"
        "QPushButton#subtleBtn { background-color: %5; color: %3; border: none; border-radius: 9px; padding: 5px 10px; font-size: 12px; font-weight: 500; }"
        "QPushButton#subtleBtn:hover { background-color: %6; }"
        "QPushButton#accentBtn { background-color: #2E9B77; color: #FFFFFF; border: none; border-radius: 9px; padding: 5px 12px; font-size: 12px; font-weight: 600; }"
        "QPushButton#accentBtn:hover { background-color: #268666; }"
        "QPushButton#ghostBtn { background: transparent; color: %4; border: none; border-radius: 8px; padding: 4px 8px; font-size: 11px; }"
        "QPushButton#ghostBtn:hover { background-color: %5; color: %3; }")
                                       .arg(bg, border, fg, muted, subtleBg, subtleHover));
}

QWidget *TrayFlyout::createDeviceCard(DeviceDbusInterface *device, bool isDark)
{
    auto *card = new DropDeviceCard(device->id(), isDark, m_cardContainer);
    connect(card, &DropDeviceCard::filesDropped, this, [](const QString &deviceId, const QStringList &urls) {
        ShareDbusInterface shareIface(deviceId);
        shareIface.shareUrls(urls);
    });

    auto *col = new QVBoxLayout(card);
    col->setContentsMargins(12, 10, 12, 10);
    col->setSpacing(8);

    auto *top = new QHBoxLayout();
    top->setSpacing(8);

    auto *dot = new QLabel(card);
    dot->setFixedSize(8, 8);
    dot->setStyleSheet(QStringLiteral("background-color: #34C759; border-radius: 4px;"));
    top->addWidget(dot);

    auto *name = new QLabel(device->name(), card);
    name->setObjectName(QStringLiteral("deviceName"));
    top->addWidget(name, 1);

    BatteryDbusInterface batteryIface(device->id());
    if (batteryIface.isValid() && batteryIface.charge() >= 0) {
        auto *bat = new QLabel(QString::number(batteryIface.charge()) + QLatin1Char('%'), card);
        bat->setStyleSheet(QStringLiteral(
            "background-color: rgba(52,199,89,0.16); color: #34C759; border-radius: 8px; padding: 2px 7px; font-size: 11px; font-weight: 600;"));
        top->addWidget(bat);
    }
    col->addLayout(top);

    auto *actions = new QHBoxLayout();
    actions->setSpacing(6);

    const QString devId = device->id();
    auto *sendBtn = new QPushButton(i18n("Send"), card);
    sendBtn->setObjectName(QStringLiteral("accentBtn"));
    sendBtn->setCursor(Qt::PointingHandCursor);
    connect(sendBtn, &QPushButton::clicked, this, [this, devId]() {
        hide();
        const QList<QUrl> urls = QFileDialog::getOpenFileUrls(nullptr, i18n("Send files"));
        if (urls.isEmpty()) {
            return;
        }
        QStringList urlStrings;
        for (const QUrl &u : urls) {
            urlStrings.append(u.toString());
        }
        ShareDbusInterface iface(devId);
        iface.shareUrls(urlStrings);
    });
    actions->addWidget(sendBtn);

    auto *clipBtn = new QPushButton(i18n("Clipboard"), card);
    clipBtn->setObjectName(QStringLiteral("subtleBtn"));
    clipBtn->setCursor(Qt::PointingHandCursor);
    connect(clipBtn, &QPushButton::clicked, this, [this, devId]() {
        ClipboardDbusInterface iface(devId);
        iface.sendClipboard();
        hide();
    });
    actions->addWidget(clipBtn);

    auto *ringBtn = new QPushButton(i18n("Ring"), card);
    ringBtn->setObjectName(QStringLiteral("subtleBtn"));
    ringBtn->setCursor(Qt::PointingHandCursor);
    connect(ringBtn, &QPushButton::clicked, this, [this, devId]() {
        FindMyPhoneDeviceDbusInterface iface(devId);
        iface.ring();
        hide();
    });
    actions->addWidget(ringBtn);

    auto *mirrorBtn = new QPushButton(i18n("Mirror"), card);
    mirrorBtn->setObjectName(QStringLiteral("subtleBtn"));
    mirrorBtn->setCursor(Qt::PointingHandCursor);
    connect(mirrorBtn, &QPushButton::clicked, this, [this, devId]() {
        DeviceDbusInterface dev(devId);
        dev.pluginCall(QStringLiteral("screenmirror"), QStringLiteral("startMirror"));
        hide();
    });
    actions->addWidget(mirrorBtn);

    col->addLayout(actions);
    return card;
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

    // Pairing requests first
    if (m_daemonIface) {
        const QStringList requests = m_daemonIface->pairingRequests();
        for (const QString &reqId : requests) {
            auto *dev = new DeviceDbusInterface(reqId, this);
            auto *card = new QFrame(m_cardContainer);
            card->setObjectName(QStringLiteral("deviceCard"));
            card->setStyleSheet(QStringLiteral(
                "QFrame#deviceCard { background-color: %1; border: 1px solid #2E9B77; border-radius: 14px; }")
                                    .arg(dark ? QStringLiteral("#252528") : QStringLiteral("#FFFFFF")));
            auto *row = new QHBoxLayout(card);
            row->setContentsMargins(12, 10, 12, 10);
            auto *label = new QLabel(i18n("Pair with %1?", dev->name()), card);
            label->setObjectName(QStringLiteral("deviceName"));
            row->addWidget(label, 1);

            auto *accept = new QPushButton(i18n("Pair"), card);
            accept->setObjectName(QStringLiteral("accentBtn"));
            connect(accept, &QPushButton::clicked, dev, &DeviceDbusInterface::acceptPairing);
            row->addWidget(accept);

            auto *reject = new QPushButton(i18n("Decline"), card);
            reject->setObjectName(QStringLiteral("subtleBtn"));
            connect(reject, &QPushButton::clicked, dev, &DeviceDbusInterface::cancelPairing);
            row->addWidget(reject);

            dev->setParent(card);
            m_cardsLayout->addWidget(card);
        }
    }

    const int count = m_devicesModel ? m_devicesModel->rowCount() : 0;
    if (count == 0) {
        auto *empty = new QLabel(i18n("No connected devices yet.\nOpen Sync to scan the QR code."), m_cardContainer);
        empty->setObjectName(QStringLiteral("deviceMeta"));
        empty->setAlignment(Qt::AlignCenter);
        empty->setWordWrap(true);
        empty->setContentsMargins(12, 24, 12, 24);
        m_cardsLayout->addWidget(empty);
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

    m_cardsLayout->addStretch(1);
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
