/*
 * SPDX-FileCopyrightText: 2017 Aleix Pol Gonzalez <aleixpol@kde.org>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include <QAbstractButton>
#include <QAbstractListModel>
#include <QApplication>
#include <QColor>
#include <QCommandLineParser>
#include <QDBusMessage>
#include <QDialog>
#include <QFileDialog>
#include <QFileInfo>
#include <QFrame>
#include <QGraphicsDropShadowEffect>
#include <QGuiApplication>
#include <QHBoxLayout>
#include <QIcon>
#include <QKeyEvent>
#include <QLabel>
#include <QMessageBox>
#include <QPalette>
#include <QPushButton>
#include <QQuickStyle>
#include <QScrollArea>
#include <QTextStream>
#include <QUrl>
#include <QVBoxLayout>
#include <QtContainerFwd>

#include <KAboutData>
#include <KColorSchemeManager>
#include <KCrash>
#include <KDBusService>
#include <KIconTheme>
#include <KLocalizedString>
#include <KUrlRequester>

#include <dbushelper.h>

#include "dbusinterfaces/dbushelpers.h"
#include "kdeconnect-version.h"
#include "models/devicesmodel.h"
#include "models/devicespluginfilterproxymodel.h"

enum class HandlerMode {
    UserInput,
    SingleArg,
    MultiArg,
};

/**
 * Show only devices that can be shared to
 */

int main(int argc, char **argv)
{
#if defined(Q_OS_WIN) || defined(Q_OS_MACOS)
    // Install KIconEngine so widget icons get recolored in dark mode. Must be called before QApplication.
    KIconTheme::initTheme();
#endif
    QApplication app(argc, argv);
    app.setWindowIcon(QIcon::fromTheme(QStringLiteral("kdeconnect")));
    const QString description = i18n("Send via Sync");
    KAboutData aboutData(QStringLiteral("kdeconnect.handler"),
                         description,
                         QStringLiteral(KDECONNECT_VERSION_STRING),
                         description,
                         KAboutLicense::GPL,
                         i18n("© 2015–2025 KDE Connect Team"));
    aboutData.addAuthor(i18n("Aleix Pol Gonzalez"), {}, QStringLiteral("aleixpol@kde.org"));
    aboutData.addAuthor(i18n("Albert Vaca Cintora"), {}, QStringLiteral("albertvaka@gmail.org"));
    aboutData.setProgramLogo(QIcon::fromTheme(QStringLiteral("kdeconnect")));
    KAboutData::setApplicationData(aboutData);

#if defined(Q_OS_WIN) || defined(Q_OS_MACOS)
    // Ensure we have a suitable color theme set for light/dark mode. KColorSchemeManager implicitly applies
    // a suitable default theme.
    KColorSchemeManager::instance();
    // Force breeze style to ensure coloring works consistently in dark mode. Specifically tab colors have
    // troubles on windows.
    QApplication::setStyle(QStringLiteral("breeze"));
    // Force breeze icon theme to ensure we can correctly adapt icons to color changes WRT dark/light mode.
    // Without this we may end up with hicolor and fail to support icon recoloring.
    QIcon::setThemeName(QStringLiteral("breeze"));
    // Match Sync's neutral/emerald Apple-like accent instead of Breeze blue.
    {
        QPalette pal = app.palette();
        const QColor emerald(QStringLiteral("#2E9B77"));
        pal.setColor(QPalette::Highlight, emerald);
        pal.setColor(QPalette::HighlightedText, Qt::white);
        pal.setColor(QPalette::Link, emerald);
#if QT_VERSION >= QT_VERSION_CHECK(6, 6, 0)
        pal.setColor(QPalette::Accent, emerald);
#endif
        app.setPalette(pal);
    }
#else
    QIcon::setFallbackThemeName(QStringLiteral("breeze"));
#endif

    // Default to org.kde.desktop style unless the user forces another style
    if (qEnvironmentVariableIsEmpty("QT_QUICK_CONTROLS_STYLE")) {
        QQuickStyle::setStyle(QStringLiteral("org.kde.desktop"));
    }

    KCrash::initialize();

    KDBusService dbusService(KDBusService::Unique);

    enum HandlerMode mode = HandlerMode::UserInput;
    QList<QUrl> toSend;

    bool open;
    QString deviceId;
    {
        QCommandLineParser parser;
        parser.addPositionalArgument(QStringLiteral("url"), i18n("URL to share"));
        parser.addOption(QCommandLineOption(QStringLiteral("device"), i18n("Select a device"), i18n("id")));
        parser.addOption(QCommandLineOption(QStringLiteral("open"), i18n("Automatically open the file on the remote device, when supported")));
        aboutData.setupCommandLine(&parser);
        parser.process(app);
        aboutData.processCommandLine(&parser);
        open = parser.isSet(QStringLiteral("open"));
        deviceId = parser.value(QStringLiteral("device"));

        for (auto arg : parser.positionalArguments()) {
            toSend += QUrl::fromUserInput(arg, QDir::currentPath(), QUrl::AssumeLocalFile);
        }
        if (parser.positionalArguments().count() > 1) {
            mode = HandlerMode::MultiArg;
        } else if (parser.positionalArguments().count() == 1) {
            mode = HandlerMode::SingleArg;
        }
    }

    DevicesModel model;
    model.setDisplayFilter(DevicesModel::Paired | DevicesModel::Reachable);
    DevicesPluginFilterProxyModel proxyModel;
    proxyModel.setPluginFilter(QStringLiteral("kdeconnect_share"));
    proxyModel.setSourceModel(&model);

    QString selectedDeviceId = deviceId;
    QDialog dialog;
    dialog.setWindowTitle(description);
    dialog.setWindowFlags(Qt::Dialog | Qt::FramelessWindowHint);
    dialog.setAttribute(Qt::WA_TranslucentBackground, true);
    dialog.setFixedWidth(360);

    const bool dark = QGuiApplication::palette().color(QPalette::Window).lightnessF() < 0.5;
    const QString bg = dark ? QStringLiteral("#161618") : QStringLiteral("#ECE7DD");
    const QString cardBg = dark ? QStringLiteral("#242427") : QStringLiteral("#F7F4EC");
    const QString cardHover = dark ? QStringLiteral("#2E2E32") : QStringLiteral("#FFFFFF");
    const QString border = dark ? QStringLiteral("rgba(255,255,255,0.12)") : QStringLiteral("rgba(0,0,0,0.09)");
    const QString fg = dark ? QStringLiteral("#F5F3EE") : QStringLiteral("#262421");
    const QString muted = dark ? QStringLiteral("#9E9B95") : QStringLiteral("#6A665E");
    const QString subtleBg = dark ? QStringLiteral("rgba(255,255,255,0.09)") : QStringLiteral("rgba(0,0,0,0.07)");
    const QString accent = dark ? QStringLiteral("#3EC499") : QStringLiteral("#2E9B77");

    auto *outer = new QVBoxLayout(&dialog);
    outer->setContentsMargins(12, 12, 12, 12);

    auto *sheet = new QFrame(&dialog);
    sheet->setObjectName(QStringLiteral("shareSheet"));
    sheet->setStyleSheet(QStringLiteral(
        "QFrame#shareSheet { background-color: %1; border: 1px solid %2; border-radius: 22px; font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; }"
        "QLabel#sheetTitle { color: %3; font-size: 16px; font-weight: 600; background: transparent; }"
        "QLabel#sheetSub { color: %4; font-size: 12px; background: transparent; }"
        "QPushButton#deviceBtn { background-color: %5; color: %3; border: 1px solid %2; border-radius: 16px; padding: 11px 14px; text-align: left; font-size: 13px; font-weight: 600; }"
        "QPushButton#deviceBtn:hover { background-color: %7; border-color: %8; }"
        "QPushButton#cancelBtn { background-color: %6; color: %3; border: none; border-radius: 12px; padding: 6px 14px; font-size: 12px; font-weight: 600; }"
        "QPushButton#cancelBtn:hover { background-color: %7; }")
                             .arg(bg, border, fg, muted, cardBg, subtleBg, cardHover, accent));

    auto *shadow = new QGraphicsDropShadowEffect(sheet);
    shadow->setBlurRadius(24);
    shadow->setOffset(0, 8);
    shadow->setColor(QColor(0, 0, 0, 80));
    sheet->setGraphicsEffect(shadow);

    auto *layout = new QVBoxLayout(sheet);
    layout->setContentsMargins(16, 16, 16, 14);
    layout->setSpacing(10);

    // Header
    auto *header = new QHBoxLayout();
    auto *iconLabel = new QLabel(sheet);
    iconLabel->setPixmap(QIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg")).pixmap(24, 24));
    header->addWidget(iconLabel);

    auto *title = new QLabel(description, sheet);
    title->setObjectName(QStringLiteral("sheetTitle"));
    header->addWidget(title, 1);

    auto *closeBtn = new QPushButton(i18n("Cancel"), sheet);
    closeBtn->setObjectName(QStringLiteral("cancelBtn"));
    closeBtn->setCursor(Qt::PointingHandCursor);
    QObject::connect(closeBtn, &QPushButton::clicked, &dialog, &QDialog::reject);
    header->addWidget(closeBtn);
    layout->addLayout(header);

    KUrlRequester *urlRequester = nullptr;
    if (mode == HandlerMode::UserInput) {
        urlRequester = new KUrlRequester(sheet);
        urlRequester->setStartDir(QUrl::fromLocalFile(QDir::homePath()));
        urlRequester->setPlaceholderText(i18nc("Placeholder for input field that should contain a file/URL to share", "Local file or web URL"));
        urlRequester->setFocus();
        layout->addWidget(urlRequester);
    } else if (mode == HandlerMode::SingleArg) {
        const QUrl &urlToShare = toSend.constFirst();
        const QString displayText = urlToShare.isLocalFile() ? QFileInfo(urlToShare.toLocalFile()).fileName() : urlToShare.toDisplayString();
        auto *sub = new QLabel(i18n("Tap a device to send: %1", displayText), sheet);
        sub->setObjectName(QStringLiteral("sheetSub"));
        sub->setWordWrap(true);
        layout->addWidget(sub);
    } else {
        auto *sub = new QLabel(i18np("Tap a device to send %1 item", "Tap a device to send %1 items", toSend.count()), sheet);
        sub->setObjectName(QStringLiteral("sheetSub"));
        layout->addWidget(sub);
    }

    auto *scroll = new QScrollArea(sheet);
    scroll->setWidgetResizable(true);
    scroll->setFrameShape(QFrame::NoFrame);
    scroll->setMaximumHeight(260);
    scroll->setStyleSheet(QStringLiteral("QScrollArea { background: transparent; } QScrollArea > QWidget > QWidget { background: transparent; }"));
    auto *devicesHost = new QWidget(scroll);
    auto *devicesLayout = new QVBoxLayout(devicesHost);
    devicesLayout->setContentsMargins(0, 0, 0, 0);
    devicesLayout->setSpacing(8);
    scroll->setWidget(devicesHost);
    layout->addWidget(scroll);

    auto rebuildDevices = [&]() {
        while (QLayoutItem *item = devicesLayout->takeAt(0)) {
            if (QWidget *w = item->widget()) {
                w->deleteLater();
            }
            delete item;
        }
        const int count = proxyModel.rowCount();
        if (count == 0) {
            auto *empty = new QLabel(i18n("Looking for nearby Sync devices…"), devicesHost);
            empty->setObjectName(QStringLiteral("sheetSub"));
            empty->setAlignment(Qt::AlignCenter);
            empty->setContentsMargins(8, 20, 8, 20);
            devicesLayout->addWidget(empty);
        } else {
            for (int i = 0; i < count; ++i) {
                const QModelIndex idx = proxyModel.index(i, 0);
                const QString id = idx.data(DevicesModel::IdModelRole).toString();
                const QString name = idx.data(Qt::DisplayRole).toString();
                auto *btn = new QPushButton(QStringLiteral("●  ") + name, devicesHost);
                btn->setObjectName(QStringLiteral("deviceBtn"));
                btn->setCursor(Qt::PointingHandCursor);
                QObject::connect(btn, &QPushButton::clicked, &dialog, [&dialog, &selectedDeviceId, id]() {
                    selectedDeviceId = id;
                    dialog.accept();
                });
                devicesLayout->addWidget(btn);
            }
        }
        devicesLayout->addStretch(1);
        dialog.adjustSize();
    };

    QObject::connect(&proxyModel, &QAbstractItemModel::rowsInserted, &dialog, rebuildDevices);
    QObject::connect(&proxyModel, &QAbstractItemModel::rowsRemoved, &dialog, rebuildDevices);
    rebuildDevices();

    outer->addWidget(sheet);

    if (dialog.exec() != QDialog::Accepted || selectedDeviceId.isEmpty()) {
        return 1;
    }

    if (mode == HandlerMode::UserInput && urlRequester) {
        toSend.append(urlRequester->url());
    }
    if (toSend.isEmpty()) {
        return 1;
    }

    for (const auto &url : toSend) {
        if (!url.isEmpty()) {
            const QString action = open && url.isLocalFile() ? QStringLiteral("openFile") : QStringLiteral("shareUrl");

            QDBusMessage msg = QDBusMessage::createMethodCall(QStringLiteral("org.kde.kdeconnect"),
                                                              QLatin1String("/modules/kdeconnect/devices/%1/share").arg(selectedDeviceId),
                                                              QStringLiteral("org.kde.kdeconnect.device.share"),
                                                              action);
            msg.setArguments({url.toString()});
            blockOnReply(QDBusConnection::sessionBus().asyncCall(msg));
        } else {
            QMessageBox::critical(nullptr, description, i18n("Couldn't share %1", url.toString()));
            return 1;
        }
    }
    return 0;
}
