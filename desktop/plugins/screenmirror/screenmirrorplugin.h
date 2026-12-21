/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#pragma once

#include <QLabel>
#include <QPointer>
#include <QWidget>

#include <core/kdeconnectplugin.h>

#define PACKET_TYPE_SCREENMIRROR_REQUEST QStringLiteral("kdeconnect.screenmirror.request")
#define PACKET_TYPE_SCREENMIRROR_FRAME QStringLiteral("kdeconnect.screenmirror.frame")
#define PACKET_TYPE_SCREENMIRROR_STATUS QStringLiteral("kdeconnect.screenmirror.status")

class ScreenMirrorPlugin : public KdeConnectPlugin
{
    Q_OBJECT
    Q_CLASSINFO("D-Bus Interface", "org.kde.kdeconnect.device.screenmirror")

public:
    using KdeConnectPlugin::KdeConnectPlugin;
    ~ScreenMirrorPlugin() override;

    Q_SCRIPTABLE void startMirror();
    Q_SCRIPTABLE void stopMirror();

    void receivePacket(const NetworkPacket &np) override;
    QString dbusPath() const override;

private:
    void ensureWindow();

    QPointer<QWidget> m_window;
    QPointer<QLabel> m_videoLabel;
};
