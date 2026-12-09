/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#ifndef CLOUDLINKPROVIDER_H
#define CLOUDLINKPROVIDER_H

#include "../linkprovider.h"

#include <QByteArray>
#include <QHash>
#include <QSslSocket>
#include <QTimer>

class CloudDeviceLink;

class KDECONNECTCORE_EXPORT CloudLinkProvider : public LinkProvider
{
    Q_OBJECT

public:
    explicit CloudLinkProvider(bool disabled = true);
    ~CloudLinkProvider() override;

    QString id() const override
    {
        return QStringLiteral("cloud");
    }

    QString displayName() const override
    {
        return i18nc("@info", "Sync Cloud (OCI)");
    }

    int priority() override
    {
        return 20;
    }

    void enable() override;
    void disable() override;

    bool sendPacketToDevice(const QString &deviceId, NetworkPacket &np);

public Q_SLOTS:
    void onStart() override;
    void onStop() override;
    void onNetworkChange() override;
    void onLinkDestroyed(const QString &deviceId, DeviceLink *oldPtr) override;

private Q_SLOTS:
    void onSocketConnected();
    void onSocketReadyRead();
    void onSocketDisconnected();
    void reconnect();

private:
    void sendWebSocketText(const QByteArray &utf8);
    void sendHello();
    void handleServerMessage(const QByteArray &utf8);
    void teardownSocket();

    bool m_disabled;
    bool m_handshakeDone = false;
    QSslSocket *m_socket = nullptr;
    QByteArray m_readBuffer;
    QByteArray m_wsFragmentBuffer;
    QTimer m_reconnectTimer;
    QTimer m_pingTimer;
    QHash<QString, CloudDeviceLink *> m_links;
    QString m_activeUrl;
};

#endif // CLOUDLINKPROVIDER_H
