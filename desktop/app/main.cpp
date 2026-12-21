/**
 * SPDX-FileCopyrightText: 2018 Aleix Pol Gonzalez <aleixpol@kde.org>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include <QApplication>
#include <QColor>
#include <QCommandLineParser>
#include <QDBusConnection>
#include <QDBusConnectionInterface>
#include <QIcon>
#include <QPalette>
#include <QProcess>
#include <QQmlApplicationEngine>
#include <QQuickStyle>
#include <QStandardPaths>
#include <QWindow>

#include "kdeconnect-version.h"
#include <KAboutData>
#include <KColorSchemeManager>
#include <KCrash>
#include <KDBusService>
#include <KLocalizedQmlContext>
#include <KLocalizedString>
#include <QQmlContext>

#include "raisewindow.h"
#include "qrcodeimageprovider.h"

class ScrcpyHelper : public QObject
{
    Q_OBJECT
public:
    explicit ScrcpyHelper(QObject *parent = nullptr)
        : QObject(parent)
    {
    }

    Q_INVOKABLE bool launch(const QString &deviceName) const
    {
        const QString scrcpyExecutable = QStandardPaths::findExecutable(QStringLiteral("scrcpy"));
        if (scrcpyExecutable.isEmpty()) {
            return false;
        }
        return QProcess::startDetached(scrcpyExecutable, {QStringLiteral("--window-title"), QStringLiteral("Sync — ") + deviceName});
    }
};

int main(int argc, char *argv[])
{
    QApplication app(argc, argv);
    KLocalizedString::setApplicationDomain("kdeconnect-app");
    const QIcon syncAppIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg"));
    app.setWindowIcon(syncAppIcon);
    KAboutData aboutData(QStringLiteral("kdeconnect.app"),
                         i18n("Sync"),
                         QStringLiteral(KDECONNECT_VERSION_STRING),
                         i18n("Sync"),
                         KAboutLicense::GPL,
                         i18n("© 2026 Sync"));
    aboutData.addAuthor(i18n("Aleix Pol Gonzalez"), {}, QStringLiteral("aleixpol@kde.org"));
    aboutData.addAuthor(i18n("Albert Vaca Cintora"), {}, QStringLiteral("albertvaka@kde.org"));
    aboutData.setTranslator(i18nc("NAME OF TRANSLATORS", "Your names"), i18nc("EMAIL OF TRANSLATORS", "Your emails"));
    aboutData.setBugAddress("https://github.com/SvishOps/Sync/issues");
    aboutData.setProgramLogo(syncAppIcon);
    KAboutData::setApplicationData(aboutData);

    KCrash::initialize();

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
    // Replace Breeze's default blue accent with Sync's neutral/emerald Apple-like accent.
    {
        QPalette pal = app.palette();
        const QColor emerald(QStringLiteral("#2E9B77"));
        const bool isDark = pal.color(QPalette::Window).lightnessF() < 0.5;
        pal.setColor(QPalette::Highlight, emerald);
        pal.setColor(QPalette::HighlightedText, Qt::white);
        pal.setColor(QPalette::Link, emerald);
        pal.setColor(QPalette::LinkVisited, QColor(QStringLiteral("#247D60")));
#if QT_VERSION >= QT_VERSION_CHECK(6, 6, 0)
        pal.setColor(QPalette::Accent, emerald);
#endif
        if (isDark) {
            pal.setColor(QPalette::Window, QColor(QStringLiteral("#141416")));
            pal.setColor(QPalette::Base, QColor(QStringLiteral("#1C1C1E")));
            pal.setColor(QPalette::AlternateBase, QColor(QStringLiteral("#232326")));
            pal.setColor(QPalette::Button, QColor(QStringLiteral("#2A2A2E")));
            pal.setColor(QPalette::WindowText, QColor(QStringLiteral("#F5F5F7")));
            pal.setColor(QPalette::Text, QColor(QStringLiteral("#F5F5F7")));
            pal.setColor(QPalette::ButtonText, QColor(QStringLiteral("#F5F5F7")));
        } else {
            pal.setColor(QPalette::Window, QColor(QStringLiteral("#F5F5F7")));
            pal.setColor(QPalette::Base, QColor(QStringLiteral("#FFFFFF")));
            pal.setColor(QPalette::AlternateBase, QColor(QStringLiteral("#EFEFF4")));
            pal.setColor(QPalette::Button, QColor(QStringLiteral("#E9E9EE")));
            pal.setColor(QPalette::WindowText, QColor(QStringLiteral("#1D1D1F")));
            pal.setColor(QPalette::Text, QColor(QStringLiteral("#1D1D1F")));
            pal.setColor(QPalette::ButtonText, QColor(QStringLiteral("#1D1D1F")));
        }
        app.setPalette(pal);
    }
#else
    QIcon::setFallbackThemeName(QStringLiteral("breeze"));
#endif

    // Default to org.kde.desktop style unless the user forces another style
    if (qEnvironmentVariableIsEmpty("QT_QUICK_CONTROLS_STYLE")) {
        QQuickStyle::setStyle(QStringLiteral("org.kde.desktop"));
    }

    QString device;
    QString config;
    bool replace = false;
    {
        QCommandLineParser parser;
        QCommandLineOption deviceOption(QStringLiteral("device"), i18nc("@info:shell", "Device id to open the app in"), QStringLiteral("device-id"));
        parser.addOption(deviceOption);
        QCommandLineOption configOption(QStringLiteral("plugin-config"),
                                        i18nc("@info:shell", "Configuration module to show, requires --device to be set."),
                                        QStringLiteral("plugin-id"));
        parser.addOption(configOption);

        QCommandLineOption replaceOption({QStringLiteral("replace")}, i18nc("command line description", "Replace an existing instance"));
        parser.addOption(replaceOption);

        parser.addPositionalArgument(QStringLiteral("url"), i18n("URL to share"));
        aboutData.setupCommandLine(&parser);
        parser.process(app);
        aboutData.processCommandLine(&parser);
        if (parser.positionalArguments().count() == 1) {
            const QString urlToShare = parser.positionalArguments().constFirst();
            const QString kdeconnectHandlerExecutable =
                QStandardPaths::findExecutable(QStringLiteral("sync-handler"), {QCoreApplication::applicationDirPath()});
            if (!kdeconnectHandlerExecutable.isEmpty()) {
                QProcess::startDetached(kdeconnectHandlerExecutable, {urlToShare});
                return 0; // exit the app once kdeconnect-handler is started
            }
        }
        replace = parser.isSet(replaceOption);
        if (parser.isSet(deviceOption)) {
            device = parser.value(deviceOption);
            replace = true;
        }
        if (parser.isSet(configOption)) {
            config = parser.value(configOption);
        }
    }

    KDBusService::StartupOptions flags = KDBusService::Unique;
    if (replace) {
        flags |= KDBusService::Replace;
    }
    KDBusService dbusService(flags);
#if defined(Q_OS_WIN)
    // Ensure the background daemon/indicator process is running whenever Sync app opens.
    if (auto *bus = QDBusConnection::sessionBus().interface(); !bus || !bus->isServiceRegistered(QStringLiteral("org.kde.kdeconnect"))) {
        const QString appDir = QCoreApplication::applicationDirPath();
        QString indicatorExe = QStandardPaths::findExecutable(QStringLiteral("sync-indicator"), {appDir});
        if (indicatorExe.isEmpty()) {
            indicatorExe = QStandardPaths::findExecutable(QStringLiteral("kdeconnect-indicator"), {appDir});
        }
        if (!indicatorExe.isEmpty()) {
            QProcess::startDetached(indicatorExe, {});
        }
    }
#endif
    ScrcpyHelper scrcpyHelper;
    QrPairingHelper qrPairingHelper;
    QQmlApplicationEngine engine;
    engine.addImageProvider(QStringLiteral("qrcode"), new QrCodeImageProvider(&qrPairingHelper));
    engine.rootContext()->setContextProperty(QStringLiteral("scrcpyHelper"), &scrcpyHelper);
    engine.rootContext()->setContextProperty(QStringLiteral("qrPairingHelper"), &qrPairingHelper);
    KLocalization::setupLocalizedContext(&engine);
    engine.loadFromModule("org.kde.kdeconnect.app", "Main");

    if (engine.rootObjects().isEmpty()) {
        qWarning() << "Failed to load the app" << engine.hasError();
        return 1;
    }
    auto window = qobject_cast<QWindow *>(engine.rootObjects().constFirst());
    if (!device.isEmpty()) {
        auto mo = window->metaObject();
        mo->invokeMethod(window, "openDevice", Qt::QueuedConnection, Q_ARG(QVariant, device), Q_ARG(QVariant, config));
    }
    raiseWindow(window);
    QObject::connect(&dbusService, &KDBusService::activateRequested, window, [window](const QStringList & /*arguments*/, const QString & /*workingDirectory*/) {
        raiseWindow(window);
    });
    return app.exec();
}

#include "main.moc"
