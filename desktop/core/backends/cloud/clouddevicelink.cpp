/**
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "clouddevicelink.h"
#include "cloudlinkprovider.h"

CloudDeviceLink::CloudDeviceLink(const DeviceInfo &deviceInfo, CloudLinkProvider *parent, const QString &serverUrl)
    : DeviceLink(deviceInfo.id, parent)
    , m_deviceInfo(deviceInfo)
    , m_provider(parent)
    , m_serverUrl(serverUrl)
{
}

bool CloudDeviceLink::sendPacket(NetworkPacket &np)
{
    return m_provider && m_provider->sendPacketToDevice(m_deviceInfo.id, np);
}

void CloudDeviceLink::deliverPacket(const NetworkPacket &np)
{
    Q_EMIT receivedPacket(np);
}

#include "moc_clouddevicelink.cpp"
