/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "screenmirrorplugin.h"

#include <KLocalizedString>
#include <KPluginFactory>

#include <QApplication>
#include <QByteArray>
#include <QGuiApplication>
#include <QHBoxLayout>
#include <QIcon>
#include <QImage>
#include <QPalette>
#include <QPixmap>
#include <QProcess>
#include <QPushButton>
#include <QStandardPaths>
#include <QVBoxLayout>

#include <core/device.h>

K_PLUGIN_CLASS_WITH_JSON(ScreenMirrorPlugin, "kdeconnect_screenmirror.json")

ScreenMirrorPlugin::~ScreenMirrorPlugin()
{
    if (m_window) {
        m_window->close();
        m_window->deleteLater();
    }
}

void ScreenMirrorPlugin::ensureWindow()
{
    if (m_window) {
        m_window->show();
        m_window->raise();
        m_window->activateWindow();
        return;
    }

    const bool dark = QGuiApplication::palette().color(QPalette::Window).lightnessF() < 0.5;
    const QString bg = dark ? QStringLiteral("#161618") : QStringLiteral("#ECE7DD");
    const QString cardBg = dark ? QStringLiteral("#242427") : QStringLiteral("#F7F4EC");
    const QString stageBg = dark ? QStringLiteral("#0E0E10") : QStringLiteral("#1C1C1F");
    const QString border = dark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.08)");
    const QString fg = dark ? QStringLiteral("#F5F3EE") : QStringLiteral("#262421");
    const QString muted = dark ? QStringLiteral("#9E9B95") : QStringLiteral("#6A665E");
    const QString subtleBtn = dark ? QStringLiteral("rgba(255,255,255,0.10)") : QStringLiteral("rgba(0,0,0,0.07)");
    const QString subtleHover = dark ? QStringLiteral("rgba(255,255,255,0.16)") : QStringLiteral("rgba(0,0,0,0.12)");
    const QString accent = dark ? QStringLiteral("#3EC499") : QStringLiteral("#2E9B77");
    const QString accentHover = dark ? QStringLiteral("#4AD1A6") : QStringLiteral("#268666");
    const QString accentFg = dark ? QStringLiteral("#07251B") : QStringLiteral("#FFFFFF");

    auto *win = new QWidget();
    win->setWindowTitle(QStringLiteral("Sync — ") + device()->name());
    QIcon syncIcon(QStringLiteral(":/icons/kdeconnect/kdeconnect.svg"));
    if (syncIcon.isNull() && qApp) {
        syncIcon = qApp->windowIcon();
    }
    if (!syncIcon.isNull()) {
        win->setWindowIcon(syncIcon);
    }
    win->setAttribute(Qt::WA_DeleteOnClose);
    win->resize(420, 820);
    win->setStyleSheet(QStringLiteral(
        "QWidget#mirrorRoot { background-color: %1; font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; }"
        "QWidget#headerCard { background-color: %2; border: 1px solid %3; border-radius: 18px; }"
        "QLabel { font-family: 'Segoe UI Variable Text', 'Segoe UI', 'Inter', sans-serif; background: transparent; }"
        "QLabel#deviceTitle { color: %4; font-size: 14px; font-weight: 700; }"
        "QLabel#deviceSub { color: %5; font-size: 11px; }"
        "QLabel#videoStage { background-color: %6; border: 1px solid %3; border-radius: 22px; color: #C7C5BE; font-size: 13px; padding: 24px; }"
        "QPushButton#pillBtn { background-color: %7; color: %4; border: none; border-radius: 14px; padding: 6px 12px; font-size: 12px; font-weight: 600; }"
        "QPushButton#pillBtn:hover { background-color: %8; }"
        "QPushButton#accentBtn { background-color: %9; color: %11; border: none; border-radius: 14px; padding: 6px 12px; font-size: 12px; font-weight: 700; }"
        "QPushButton#accentBtn:hover { background-color: %10; }"
        "QPushButton#stopBtn { background-color: rgba(230,57,70,0.16); color: #E63946; border: 1px solid rgba(230,57,70,0.40); border-radius: 14px; padding: 6px 13px; font-size: 12px; font-weight: 700; }"
        "QPushButton#stopBtn:hover { background-color: #E63946; color: #FFFFFF; }")
                           .arg(bg, cardBg, border, fg, muted, stageBg, subtleBtn, subtleHover, accent, accentHover, accentFg));
    win->setObjectName(QStringLiteral("mirrorRoot"));

    auto *layout = new QVBoxLayout(win);
    layout->setContentsMargins(14, 14, 14, 14);
    layout->setSpacing(12);

    auto *headerCard = new QWidget(win);
    headerCard->setObjectName(QStringLiteral("headerCard"));
    headerCard->setAttribute(Qt::WA_StyledBackground, true);
    auto *toolbar = new QHBoxLayout(headerCard);
    toolbar->setContentsMargins(12, 10, 12, 10);
    toolbar->setSpacing(8);

    auto *logoLbl = new QLabel(headerCard);
    logoLbl->setFixedSize(26, 26);
    if (!syncIcon.isNull()) {
        logoLbl->setPixmap(syncIcon.pixmap(26, 26));
    }
    toolbar->addWidget(logoLbl);

    auto *titleCol = new QVBoxLayout();
    titleCol->setContentsMargins(0, 0, 0, 0);
    titleCol->setSpacing(1);
    auto *titleLabel = new QLabel(device()->name(), headerCard);
    titleLabel->setObjectName(QStringLiteral("deviceTitle"));
    auto *subLabel = new QLabel(i18n("Screen Mirroring"), headerCard);
    subLabel->setObjectName(QStringLiteral("deviceSub"));
    titleCol->addWidget(titleLabel);
    titleCol->addWidget(subLabel);
    toolbar->addLayout(titleCol, 1);

    auto *retryBtn = new QPushButton(i18n("Retry"), headerCard);
    retryBtn->setObjectName(QStringLiteral("accentBtn"));
    retryBtn->setCursor(Qt::PointingHandCursor);
    connect(retryBtn, &QPushButton::clicked, this, [this]() {
        if (m_videoLabel) {
            m_videoLabel->setText(i18n("Request sent — check your phone notification banner and tap Allow."));
        }
        NetworkPacket np(PACKET_TYPE_SCREENMIRROR_REQUEST);
        np.set(QStringLiteral("action"), QStringLiteral("start"));
        sendPacket(np);
    });
    toolbar->addWidget(retryBtn);

    const QString scrcpyExe = QStandardPaths::findExecutable(QStringLiteral("scrcpy"));
    if (!scrcpyExe.isEmpty()) {
        auto *scrcpyBtn = new QPushButton(i18n("Pro Control"), headerCard);
        scrcpyBtn->setObjectName(QStringLiteral("pillBtn"));
        scrcpyBtn->setCursor(Qt::PointingHandCursor);
        scrcpyBtn->setToolTip(i18n("Switch to scrcpy with full mouse & keyboard control"));
        connect(scrcpyBtn, &QPushButton::clicked, win, [this, scrcpyExe]() {
            stopMirror();
            QProcess::startDetached(scrcpyExe, {QStringLiteral("--window-title"), QStringLiteral("Sync — ") + device()->name()});
        });
        toolbar->addWidget(scrcpyBtn);
    }

    auto *stopBtn = new QPushButton(i18n("Stop"), headerCard);
    stopBtn->setObjectName(QStringLiteral("stopBtn"));
    stopBtn->setCursor(Qt::PointingHandCursor);
    connect(stopBtn, &QPushButton::clicked, this, &ScreenMirrorPlugin::stopMirror);
    toolbar->addWidget(stopBtn);
    layout->addWidget(headerCard);

    auto *video = new QLabel(i18n("Waiting for permission on your phone…\n\nCheck your phone notification banner and tap Allow."), win);
    video->setObjectName(QStringLiteral("videoStage"));
    video->setAlignment(Qt::AlignCenter);
    video->setWordWrap(true);
    video->setMinimumSize(320, 560);
    layout->addWidget(video, 1);

    connect(win, &QWidget::destroyed, this, [this]() {
        NetworkPacket np(PACKET_TYPE_SCREENMIRROR_REQUEST);
        np.set(QStringLiteral("action"), QStringLiteral("stop"));
        sendPacket(np);
    });

    m_window = win;
    m_videoLabel = video;
    m_window->show();
}

void ScreenMirrorPlugin::startMirror()
{
    ensureWindow();
    NetworkPacket np(PACKET_TYPE_SCREENMIRROR_REQUEST);
    np.set(QStringLiteral("action"), QStringLiteral("start"));
    sendPacket(np);
}

void ScreenMirrorPlugin::stopMirror()
{
    NetworkPacket np(PACKET_TYPE_SCREENMIRROR_REQUEST);
    np.set(QStringLiteral("action"), QStringLiteral("stop"));
    sendPacket(np);
    if (m_window) {
        m_window->close();
    }
}

void ScreenMirrorPlugin::receivePacket(const NetworkPacket &np)
{
    if (np.type() == PACKET_TYPE_SCREENMIRROR_STATUS) {
        if (!m_videoLabel) {
            return;
        }
        const QString status = np.get<QString>(QStringLiteral("status"));
        const QString msg = np.get<QString>(QStringLiteral("message"));
        if (status == QStringLiteral("waiting")) {
            m_videoLabel->setText(msg.isEmpty() ? i18n("Check your phone notification banner and tap Allow to start mirroring.") : msg);
        } else if (status == QStringLiteral("denied")) {
            m_videoLabel->setText(msg.isEmpty() ? i18n("Screen mirroring permission was declined on your phone.\n\nClick Retry above to ask again.") : msg);
        } else if (status == QStringLiteral("stopped")) {
            m_videoLabel->setText(i18n("Screen mirroring stopped."));
        } else if (status == QStringLiteral("started")) {
            m_videoLabel->setText(i18n("Starting stream…"));
        }
        return;
    }

    if (np.type() != PACKET_TYPE_SCREENMIRROR_FRAME || !np.hasPayload()) {
        return;
    }

    auto payload = np.payload();
    const qint64 expectedSize = np.payloadSize();
    auto buffer = std::make_shared<QByteArray>();
    auto rendered = std::make_shared<bool>(false);

    auto tryRender = [this, buffer, expectedSize, rendered](bool isFinished) {
        if (*rendered || !m_videoLabel) {
            return true;
        }
        if (expectedSize > 0 && buffer->size() < expectedSize && !isFinished) {
            return false;
        }
        if (expectedSize <= 0 && !isFinished) {
            return false;
        }
        *rendered = true;
        QImage img;
        if (img.loadFromData(*buffer, "JPEG")) {
            m_videoLabel->setPixmap(QPixmap::fromImage(img).scaled(m_videoLabel->size(), Qt::KeepAspectRatio, Qt::SmoothTransformation));
        }
        return true;
    };

    buffer->append(payload->readAll());
    if (!tryRender(false)) {
        auto connections = QSharedPointer<QList<QMetaObject::Connection>>::create();
        auto cleanup = [connections]() {
            for (const auto &conn : *connections) {
                QObject::disconnect(conn);
            }
            connections->clear();
        };
        connections->append(connect(payload.get(), &QIODevice::readyRead, this, [payload, buffer, tryRender, cleanup]() {
            buffer->append(payload->readAll());
            if (tryRender(false)) {
                cleanup();
            }
        }));
        connections->append(connect(payload.get(), &QIODevice::readChannelFinished, this, [payload, buffer, tryRender, cleanup]() {
            buffer->append(payload->readAll());
            tryRender(true);
            cleanup();
        }));
    }
}

QString ScreenMirrorPlugin::dbusPath() const
{
    return QLatin1String("/modules/kdeconnect/devices/%1/screenmirror").arg(device()->id());
}

#include "moc_screenmirrorplugin.cpp"
#include "screenmirrorplugin.moc"
