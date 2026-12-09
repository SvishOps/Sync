/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#ifndef CLOUDDEVICELINK_H
#define CLOUDDEVICELINK_H

#include "../devicelink.h"

class CloudLinkProvider;

class KDECONNECTCORE_EXPORT CloudDeviceLink : public DeviceLink
{
    Q_OBJECT

public:
    CloudDeviceLink(const DeviceInfo &deviceInfo, CloudLinkProvider *parent, const QString &serverUrl);

    bool sendPacket(NetworkPacket &np) override;

    DeviceInfo deviceInfo() const override
    {
        return m_deviceInfo;
    }

    QString address() const override
    {
        return m_serverUrl;
    }

    void deliverPacket(const NetworkPacket &np);

private:
    DeviceInfo m_deviceInfo;
    CloudLinkProvider *m_provider;
    QString m_serverUrl;
};

#endif // CLOUDDEVICELINK_H
