/**
 * SPDX-FileCopyrightText: 2016 Saikrishna Arcot <saiarcot895@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#include "bluetoothlinkproviderimpl.h"

#include <QBluetoothServiceInfo>
#include <QDateTime>

#include "bluetoothdevicelink.h"
#include "bluetoothlinkprovider.h"
#include "connectionmultiplexer.h"
#include "core_debug.h"
#include "dbushelper.h"
#include "kdeconnectconfig.h"
#include "multiplexchannel.h"

static const qint64 BT_CONNECT_COOLDOWN_MS = 15000;

BluetoothLinkProviderImpl::BluetoothLinkProviderImpl(bool isDisabled, BluetoothLinkProvider *parent)
    : QObject(parent)
    , mServiceUuid(QBluetoothUuid(QStringLiteral("185f3df4-3268-4e3f-9fca-d4d5059915bd")))
    , mLocalDevice(new QBluetoothLocalDevice(this))
    , mServiceDiscoveryAgent(new QBluetoothServiceDiscoveryAgent(this))
    , mDisabled(isDisabled)
    , mParent(parent)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::ctor executed";

    mServiceDiscoveryAgent->setUuidFilter(mServiceUuid);
    connect(mServiceDiscoveryAgent, &QBluetoothServiceDiscoveryAgent::serviceDiscovered, this, &BluetoothLinkProviderImpl::serviceDiscovered);

    if (mLocalDevice->isValid()) {
        connect(mLocalDevice, &QBluetoothLocalDevice::hostModeStateChanged, this, &BluetoothLinkProviderImpl::onHostModeStateChanged);
        connect(mLocalDevice, &QBluetoothLocalDevice::deviceConnected, this, &BluetoothLinkProviderImpl::onDeviceConnected);
    }

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::ctor finished";
}

void BluetoothLinkProviderImpl::onStart()
{
    if (!mDisabled) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::onStart executed";
        tryToInitialise();
        reconnectRememberedDevices();
    }
}

void BluetoothLinkProviderImpl::onStartDiscovery()
{
    if (mDisabled) {
        return;
    }
    if (!mBluetoothServer) {
        tryToInitialise();
    }
    if (!mLocalDevice || !mLocalDevice->isValid() || mLocalDevice->hostMode() == QBluetoothLocalDevice::HostPoweredOff) {
        return;
    }
    reconnectRememberedDevices();
    if (mServiceDiscoveryAgent != nullptr && !mServiceDiscoveryAgent->isActive()) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::onStartDiscovery executed";
        mServiceDiscoveryAgent->start();
    }
}

void BluetoothLinkProviderImpl::tryToInitialise()
{
    if (!mLocalDevice || !mLocalDevice->isValid()) {
        qCWarning(KDECONNECT_CORE) << "No local bluetooth adapter found";
        return;
    }
    if (mLocalDevice->hostMode() == QBluetoothLocalDevice::HostPoweredOff) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::tryToInitialise local adapter is powered off";
        return;
    }
    if (!mBluetoothServer) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::tryToInitialise re-setting up mBluetoothServer";

        mBluetoothServer = new QBluetoothServer(QBluetoothServiceInfo::RfcommProtocol, this);
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::tryToInitialise new mBluetoothServer completed";

        mBluetoothServer->setSecurityFlags(QBluetooth::Security::Encryption | QBluetooth::Security::Secure);
        connect(mBluetoothServer, &QBluetoothServer::newConnection, this, &BluetoothLinkProviderImpl::serverNewConnection);

        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::tryToInitialise About to start server listen";
        mKdeconnectService = mBluetoothServer->listen(mServiceUuid, QStringLiteral("KDE Connect"));
    }
}

void BluetoothLinkProviderImpl::stopServer()
{
    mPendingConnections.clear();
    mLastConnectAttempt.clear();
    if (mServiceDiscoveryAgent && mServiceDiscoveryAgent->isActive()) {
        mServiceDiscoveryAgent->stop();
    }
    if (!mBluetoothServer) {
        return;
    }

    mKdeconnectService.unregisterService();
    mBluetoothServer->close();
    mBluetoothServer->deleteLater();
    mBluetoothServer = nullptr;
}

void BluetoothLinkProviderImpl::onStop()
{
    if (!mDisabled) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::onStop executed";
        stopServer();
    }
}

void BluetoothLinkProviderImpl::onHostModeStateChanged(QBluetoothLocalDevice::HostMode mode)
{
    if (mDisabled) {
        return;
    }
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::onHostModeStateChanged" << mode;
    if (mode == QBluetoothLocalDevice::HostPoweredOff) {
        stopServer();
    } else {
        mLastConnectAttempt.clear();
        tryToInitialise();
        onStartDiscovery();
    }
}

void BluetoothLinkProviderImpl::onDeviceConnected(const QBluetoothAddress &address)
{
    if (mDisabled || address.isNull() || mSockets.contains(address)) {
        return;
    }
    const QString normalized = address.toString();
    const QStringList trusted = KdeConnectConfig::instance().trustedDevices();
    for (const QString &deviceId : trusted) {
        if (mLinks.contains(deviceId)) {
            continue;
        }
        const QString savedMac = KdeConnectConfig::instance().getDeviceProperty(deviceId, QStringLiteral("lastBluetoothAddress"));
        if (!savedMac.isEmpty() && savedMac.compare(normalized, Qt::CaseInsensitive) == 0) {
            qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl: Remembered trusted device connected at OS level:" << normalized;
            connectToAddress(address, true);
            return;
        }
    }
}

void BluetoothLinkProviderImpl::reconnectRememberedDevices()
{
    if (mDisabled || !mLocalDevice || !mLocalDevice->isValid() || mLocalDevice->hostMode() == QBluetoothLocalDevice::HostPoweredOff) {
        return;
    }
    const QStringList trusted = KdeConnectConfig::instance().trustedDevices();
    for (const QString &deviceId : trusted) {
        if (mLinks.contains(deviceId)) {
            continue;
        }
        const QString savedMac = KdeConnectConfig::instance().getDeviceProperty(deviceId, QStringLiteral("lastBluetoothAddress"));
        if (savedMac.isEmpty()) {
            continue;
        }
        const QBluetoothAddress address(savedMac);
        if (!address.isNull()) {
            connectToAddress(address, false);
        }
    }
}

void BluetoothLinkProviderImpl::connectToAddress(const QBluetoothAddress &address, bool force)
{
    if (address.isNull() || mSockets.contains(address)) {
        return;
    }
    const QString key = address.toString().toUpper();
    if (mPendingConnections.contains(key)) {
        return;
    }
    const qint64 now = QDateTime::currentMSecsSinceEpoch();
    const auto lastIt = mLastConnectAttempt.constFind(address);
    if (!force && lastIt != mLastConnectAttempt.cend() && now - lastIt.value() < BT_CONNECT_COOLDOWN_MS) {
        return;
    }
    mLastConnectAttempt.insert(address, now);
    mPendingConnections.insert(key);

    QBluetoothSocket *socket = new QBluetoothSocket(QBluetoothServiceInfo::RfcommProtocol, this);
    socket->setPreferredSecurityFlags(QBluetooth::Security::Encryption | QBluetooth::Security::Secure);

    QPointer<QBluetoothSocket> deleteableSocket = socket;
    connect(socket, &QBluetoothSocket::connected, this, [this, deleteableSocket, key]() {
        mPendingConnections.remove(key);
        QTimer::singleShot(500, this, [this, deleteableSocket]() {
            qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::connectToAddress after delay, executing clientConnected";
            clientConnected(deleteableSocket);
        });
    });
    connect(socket, QOverload<QBluetoothSocket::SocketError>::of(&QBluetoothSocket::errorOccurred), this, [this, deleteableSocket, address, key]() {
        mPendingConnections.remove(key);
        if (!deleteableSocket) {
            return;
        }
        qCWarning(KDECONNECT_CORE) << "Couldn't connect to remembered bluetooth socket:" << address << deleteableSocket->errorString();
        disconnect(deleteableSocket, &QBluetoothSocket::connected, this, nullptr);
        disconnect(deleteableSocket, &QBluetoothSocket::readyRead, this, nullptr);
        disconnect(deleteableSocket, QOverload<QBluetoothSocket::SocketError>::of(&QBluetoothSocket::errorOccurred), this, nullptr);
        mSockets.remove(address);
        deleteableSocket->deleteLater();
    });

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl Connecting directly to remembered address" << address;
    socket->connectToService(address, mServiceUuid);
}

void BluetoothLinkProviderImpl::enable()
{
    if (mDisabled) {
        mDisabled = false;
        tryToInitialise();
    }
}

void BluetoothLinkProviderImpl::disable()
{
    if (!mDisabled) {
        onStop();
        mDisabled = true;
        mBluetoothServer = nullptr;

        mServiceDiscoveryAgent->stop();
    }
}

void BluetoothLinkProviderImpl::onNetworkChange()
{
    if (!mDisabled) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::onNetworkChange executed";
        tryToInitialise();
        onStartDiscovery();
    }
}

void BluetoothLinkProviderImpl::connectError()
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::connectError executed";
    QBluetoothSocket *socket = qobject_cast<QBluetoothSocket *>(sender());
    if (!socket)
        return;

    qCWarning(KDECONNECT_CORE) << "Couldn't connect to bluetooth socket:" << socket->errorString();

    disconnect(socket, &QBluetoothSocket::connected, this, nullptr);
    disconnect(socket, &QBluetoothSocket::readyRead, this, nullptr);
    disconnect(socket, QOverload<QBluetoothSocket::SocketError>::of(&QBluetoothSocket::errorOccurred), this, nullptr);

    mSockets.remove(socket->peerAddress());
    socket->deleteLater();
}

void BluetoothLinkProviderImpl::addLink(BluetoothDeviceLink *deviceLink, const QString &deviceId)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::addLink executed";
    // Delete the old link first, so Device never holds both
    delete mLinks.value(deviceId);
    mLinks[deviceId] = deviceLink;

    if (deviceLink && KdeConnectConfig::instance().trustedDevices().contains(deviceId)) {
        const QString btAddr = deviceLink->address().trimmed();
        if (!btAddr.isEmpty()) {
            KdeConnectConfig::instance().setDeviceProperty(deviceId, QStringLiteral("lastBluetoothAddress"), btAddr);
        }
    }

    Q_EMIT connectionReceived(deviceLink);
}

void BluetoothLinkProviderImpl::serviceDiscovered(const QBluetoothServiceInfo &old_info)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered executed ";

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered info: " << old_info.device().address() << old_info.serviceName()
                             << old_info.serviceDescription() << old_info.socketProtocol() << old_info.isValid() << old_info.isComplete()
                             << old_info.isRegistered() << old_info.serviceClassUuids();

    QBluetoothServiceInfo info(old_info);
    info.setServiceUuid(mServiceUuid);
    const QBluetoothAddress peerAddress = info.device().address();
    const QString peerKey = peerAddress.toString().toUpper();
    if (mSockets.contains(peerAddress) || mPendingConnections.contains(peerKey)) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered sockets/pending contains address, returning";
        return;
    }
    mPendingConnections.insert(peerKey);

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered before creating socket";
    QBluetoothSocket *socket = new QBluetoothSocket(QBluetoothServiceInfo::RfcommProtocol, this);
    socket->setPreferredSecurityFlags(QBluetooth::Security::Encryption | QBluetooth::Security::Secure);

    // Delay before sending data
    QPointer<QBluetoothSocket> deleteableSocket = socket;
    connect(socket, &QBluetoothSocket::connected, this, [this, deleteableSocket, peerKey]() {
        mPendingConnections.remove(peerKey);
        QTimer::singleShot(500, this, [this, deleteableSocket]() {
            qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered after delay, executing clientConnected";
            clientConnected(deleteableSocket);
        });
    });

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered about to call connect";
    connect(socket, QOverload<QBluetoothSocket::SocketError>::of(&QBluetoothSocket::errorOccurred), this, [this, deleteableSocket, peerAddress, peerKey]() {
        mPendingConnections.remove(peerKey);
        if (!deleteableSocket) {
            return;
        }
        qCWarning(KDECONNECT_CORE) << "Couldn't connect to bluetooth socket:" << peerAddress << deleteableSocket->errorString();
        disconnect(deleteableSocket, &QBluetoothSocket::connected, this, nullptr);
        disconnect(deleteableSocket, &QBluetoothSocket::readyRead, this, nullptr);
        disconnect(deleteableSocket, QOverload<QBluetoothSocket::SocketError>::of(&QBluetoothSocket::errorOccurred), this, nullptr);
        mSockets.remove(peerAddress);
        deleteableSocket->deleteLater();
    });

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serviceDiscovered about to call connectToService";

    socket->connectToService(info);

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl Connecting to" << info.device().address();

    if (socket->error() != QBluetoothSocket::SocketError::NoSocketError) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl Socket connection error:" << socket->errorString();
    }
}

// I'm the new device and I'm connected to the existing device. Time to get data.
void BluetoothLinkProviderImpl::clientConnected(QPointer<QBluetoothSocket> socket)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::clientConnected executed";
    if (!socket)
        return;

    auto peer = socket->peerAddress();

    qCDebug(KDECONNECT_CORE) << "Connected to" << peer;

    if (mSockets.contains(socket->peerAddress())) {
        qCWarning(KDECONNECT_CORE) << "Duplicate connection to" << peer;
        socket->close();
        socket->deleteLater();
        return;
    }

    ConnectionMultiplexer *multiplexer = new ConnectionMultiplexer(socket, this);
    socket->setParent(multiplexer);

    mSockets.insert(peer, multiplexer);
    disconnect(socket, nullptr, this, nullptr);

    auto channel = QSharedPointer<MultiplexChannel>{multiplexer->getDefaultChannel().release()};
    connect(channel.data(), &MultiplexChannel::readyRead, this, [this, peer, channel]() {
        clientIdentityReceived(peer, channel);
    });
    connect(channel.data(), &MultiplexChannel::aboutToClose, this, [this, peer, channel]() {
        socketDisconnected(peer, channel.data());
    });

    if (channel->bytesAvailable())
        clientIdentityReceived(peer, channel);
    if (!channel->isOpen())
        socketDisconnected(peer, channel.data());
}

// I'm the new device and the existing device sent me data.
void BluetoothLinkProviderImpl::clientIdentityReceived(const QBluetoothAddress &peer, QSharedPointer<MultiplexChannel> socket)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::clientIdentityReceived executed";
    socket->startTransaction();

    QByteArray identityArray = socket->readLine();
    if (identityArray.isEmpty()) {
        socket->rollbackTransaction();
        return;
    }
    socket->commitTransaction();

    disconnect(socket.data(), &MultiplexChannel::readyRead, this, nullptr);

    NetworkPacket receivedPacket;
    bool success = NetworkPacket::unserialize(identityArray, &receivedPacket);

    if (!success || !DeviceInfo::isValidIdentityPacket(&receivedPacket)) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl: Invalid identity packet received";
        if (auto *mux = mSockets.take(peer)) {
            mux->deleteLater();
        }
        socket->close();
        return;
    }

    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl Received identity packet from" << peer;

    QString certificateBody = receivedPacket.get<QString>(QStringLiteral("certificate"));
    if (certificateBody.startsWith(QStringLiteral("-----BEGIN CERTIFICATE-----")) == false) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl clientIdentityReceived Fixing PEM encoding";
        certificateBody = certificateBody.prepend(QStringLiteral("-----BEGIN CERTIFICATE-----\n")).append(QStringLiteral("\n-----END CERTIFICATE-----\n"));
    }
    QSslCertificate receivedCertificate(certificateBody.toLatin1());
    DeviceInfo deviceInfo = DeviceInfo::FromIdentityPacketAndCert(receivedPacket, receivedCertificate);
    if (!isCertificateValid(deviceInfo)) {
        if (auto *mux = mSockets.take(peer)) {
            mux->deleteLater();
        }
        socket->close();
        return;
    }
    BluetoothDeviceLink *deviceLink = new BluetoothDeviceLink(deviceInfo, mParent, mSockets[peer], socket);

    DeviceInfo myDeviceInfo = KdeConnectConfig::instance().deviceInfo();
    NetworkPacket myIdentity = myDeviceInfo.toIdentityPacket();
    myIdentity.set(QStringLiteral("certificate"), QString::fromLatin1(myDeviceInfo.certificate.toPem()));
    success = deviceLink->sendPacket(myIdentity);

    if (success) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl Handshaking done (I'm the new device)";

        // We kill any possible link from this same device
        addLink(deviceLink, deviceInfo.id);

    } else {
        // Connection might be lost. Delete it.
        delete deviceLink;
    }

    // We don't delete the socket because now it's owned by the BluetoothDeviceLink
}

// I'm the existing device, a new device is kindly introducing itself.
void BluetoothLinkProviderImpl::serverNewConnection()
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serverNewConnection executed";
    auto *server = qobject_cast<QBluetoothServer *>(sender());
    if (!server || server != mBluetoothServer) {
        qCDebug(KDECONNECT_CORE) << "Ignoring connection from a stale server";
        return;
    }

    while (server->hasPendingConnections()) {
        QBluetoothSocket *socket = server->nextPendingConnection();
        handleIncomingSocket(socket);
    }
}

void BluetoothLinkProviderImpl::handleIncomingSocket(QBluetoothSocket *socket)
{
    qCDebug(KDECONNECT_CORE) << socket->peerAddress() << "Received connection";

    QBluetoothAddress peer = socket->peerAddress();

    if (mSockets.contains(peer)) {
        qCDebug(KDECONNECT_CORE) << "Duplicate connection from" << peer;
        socket->close();
        socket->deleteLater();
        return;
    }

    ConnectionMultiplexer *multiplexer = new ConnectionMultiplexer(socket, this);
    socket->setParent(multiplexer);

    qCDebug(KDECONNECT_CORE) << socket->peerAddress() << "Multiplexer Instantiated";

    mSockets.insert(peer, multiplexer);
    disconnect(socket, nullptr, this, nullptr);

    auto channel = QSharedPointer<MultiplexChannel>{multiplexer->getDefaultChannel().release()};
    connect(channel.data(), &MultiplexChannel::readyRead, this, [this, peer, channel]() {
        serverDataReceived(peer, channel);
    });
    connect(channel.data(), &MultiplexChannel::aboutToClose, this, [this, peer, channel]() {
        socketDisconnected(peer, channel.data());
    });

    if (!channel->isOpen()) {
        socketDisconnected(peer, channel.data());
        return;
    }

    qCDebug(KDECONNECT_CORE) << socket->peerAddress() << "Building and sending identity Packet ";

    DeviceInfo myDeviceInfo = KdeConnectConfig::instance().deviceInfo();
    NetworkPacket myIdentity = myDeviceInfo.toIdentityPacket();
    myIdentity.set(QStringLiteral("certificate"), QString::fromLatin1(myDeviceInfo.certificate.toPem()));
    auto identityPacket = myIdentity.serialize();

    channel->write(identityPacket);

    qCDebug(KDECONNECT_CORE) << "Sent identity packet on default channel to" << socket->peerAddress();
}

// I'm the existing device and this is the answer to my identity packet (data received)
void BluetoothLinkProviderImpl::serverDataReceived(const QBluetoothAddress &peer, QSharedPointer<MultiplexChannel> socket)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serverDataReceived executed";
    QByteArray identityArray;
    if (!socket) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serverDataReceived but socket no longer exists";
        return;
    }

    socket->startTransaction();
    if (socket->isReadable() == false || socket->canReadLine() == false) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serverDataReceived socket is not readable, bailing out";
        socket->rollbackTransaction();
        return;
    }
    identityArray = socket->readLine();

    if (identityArray.isEmpty()) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl::serverDataReceived identity array is empty, bailing out";
        socket->rollbackTransaction();
        return;
    }
    socket->commitTransaction();

    disconnect(socket.data(), &MultiplexChannel::readyRead, this, nullptr);

    NetworkPacket receivedPacket;
    bool success = NetworkPacket::unserialize(identityArray, &receivedPacket);

    if (!success || !DeviceInfo::isValidIdentityPacket(&receivedPacket)) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl: Invalid identity packet received";
        if (auto *mux = mSockets.take(peer)) {
            mux->deleteLater();
        }
        socket->close();
        return;
    }

    qCDebug(KDECONNECT_CORE) << "Received identity packet from" << peer;

    QString certificateBody = receivedPacket.get<QString>(QStringLiteral("certificate"));
    if (certificateBody.startsWith(QStringLiteral("-----BEGIN CERTIFICATE-----")) == false) {
        qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl serverDataReceived remoteDeviceInfo fixing PEM encoding";
        certificateBody = certificateBody.prepend(QStringLiteral("-----BEGIN CERTIFICATE-----\n")).append(QStringLiteral("-----END CERTIFICATE-----\n"));
    }
    QSslCertificate receivedCertificate(certificateBody.toLatin1());
    DeviceInfo deviceInfo = DeviceInfo::FromIdentityPacketAndCert(receivedPacket, receivedCertificate);
    if (!isCertificateValid(deviceInfo)) {
        if (auto *mux = mSockets.take(peer)) {
            mux->deleteLater();
        }
        socket->close();
        return;
    }
    BluetoothDeviceLink *deviceLink = new BluetoothDeviceLink(deviceInfo, mParent, mSockets[peer], socket);

    addLink(deviceLink, deviceInfo.id);
}

bool BluetoothLinkProviderImpl::isCertificateValid(const DeviceInfo &deviceInfo)
{
    QString certDeviceId = deviceInfo.certificate.subjectDisplayName();
    DBusHelper::filterNonExportableCharacters(certDeviceId);
    if (certDeviceId != deviceInfo.id) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl: DeviceID in cert doesn't match deviceID in identity packet." << deviceInfo.id << "vs"
                                   << certDeviceId;
        return false;
    }

    if (KdeConnectConfig::instance().trustedDevices().contains(deviceInfo.id)
        && deviceInfo.certificate != KdeConnectConfig::instance().getTrustedDeviceCertificate(deviceInfo.id)) {
        qCWarning(KDECONNECT_CORE) << "BluetoothLinkProviderImpl: Certificate doesn't match the one stored for trusted device" << deviceInfo.id;
        return false;
    }

    return true;
}

void BluetoothLinkProviderImpl::onLinkDestroyed(const QString &deviceId, DeviceLink *oldPtr)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl deviceLinkDestroyed" << deviceId;
    DeviceLink *link = mLinks.take(deviceId);
    Q_ASSERT(link == oldPtr);
}

void BluetoothLinkProviderImpl::socketDisconnected(const QBluetoothAddress &peer, MultiplexChannel *socket)
{
    qCDebug(KDECONNECT_CORE) << "BluetoothLinkProviderImpl socketDisconnected";
    disconnect(socket, nullptr, this, nullptr);
    qCDebug(KDECONNECT_CORE) << "socketDisconnected :: After calling disconnect";

    mSockets.remove(peer);
    qCDebug(KDECONNECT_CORE) << "socketDisconnected :: After calling remove";
}

BluetoothLinkProviderImpl::~BluetoothLinkProviderImpl()
{
}

#include "moc_bluetoothlinkproviderimpl.cpp"
