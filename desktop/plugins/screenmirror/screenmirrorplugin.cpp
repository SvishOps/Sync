/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "screenmirrorplugin.h"

#include <KLocalizedString>
#include <KPluginFactory>

#include <QByteArray>
#include <QHBoxLayout>
#include <QImage>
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

    auto *win = new QWidget();
    win->setWindowTitle(QStringLiteral("Sync — ") + device()->name());
    win->setAttribute(Qt::WA_DeleteOnClose);
    win->resize(410, 820);
    win->setStyleSheet(QStringLiteral("QWidget { background-color: #111113; color: #F2F2F7; }"));

    auto *layout = new QVBoxLayout(win);
    layout->setContentsMargins(12, 12, 12, 12);
    layout->setSpacing(10);

    auto *toolbar = new QHBoxLayout();
    auto *titleLabel = new QLabel(device()->name(), win);
    titleLabel->setStyleSheet(QStringLiteral("font-weight: 600; font-size: 14px;"));
    toolbar->addWidget(titleLabel, 1);

    const QString scrcpyExe = QStandardPaths::findExecutable(QStringLiteral("scrcpy"));
    if (!scrcpyExe.isEmpty()) {
        auto *scrcpyBtn = new QPushButton(i18n("Pro Control (scrcpy)"), win);
        scrcpyBtn->setStyleSheet(QStringLiteral("QPushButton { background-color: #2C2C2E; color: #FFFFFF; border-radius: 10px; padding: 6px 12px; }"));
        connect(scrcpyBtn, &QPushButton::clicked, win, [this, scrcpyExe]() {
            stopMirror();
            QProcess::startDetached(scrcpyExe, {QStringLiteral("--window-title"), QStringLiteral("Sync — ") + device()->name()});
        });
        toolbar->addWidget(scrcpyBtn);
    }

    auto *stopBtn = new QPushButton(i18n("Stop"), win);
    stopBtn->setStyleSheet(QStringLiteral("QPushButton { background-color: #FF3B30; color: #FFFFFF; border-radius: 10px; padding: 6px 14px; font-weight: 600; }"));
    connect(stopBtn, &QPushButton::clicked, this, &ScreenMirrorPlugin::stopMirror);
    toolbar->addWidget(stopBtn);
    layout->addLayout(toolbar);

    auto *video = new QLabel(i18n("Waiting for screen permission on your phone…"), win);
    video->setAlignment(Qt::AlignCenter);
    video->setMinimumSize(320, 560);
    video->setStyleSheet(QStringLiteral("QLabel { background-color: #000000; border-radius: 22px; color: #8E8E93; }"));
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
            m_videoLabel->setText(msg.isEmpty() ? i18n("Check your phone notification to allow screen mirroring…") : msg);
        } else if (status == QStringLiteral("denied")) {
            m_videoLabel->setText(msg.isEmpty() ? i18n("Screen mirroring permission was declined on your phone.") : msg);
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
