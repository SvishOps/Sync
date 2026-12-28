/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#ifndef QRCODEIMAGEPROVIDER_H
#define QRCODEIMAGEPROVIDER_H

#include <QImage>
#include <QMutex>
#include <QObject>
#include <QPointer>
#include <QQuickImageProvider>
#include <QString>

class QrPairingHelper : public QObject
{
    Q_OBJECT
    Q_PROPERTY(QString deviceId READ deviceId NOTIFY pairingInfoChanged)
    Q_PROPERTY(QString deviceName READ deviceName NOTIFY pairingInfoChanged)
    Q_PROPERTY(QString lanIp READ lanIp NOTIFY pairingInfoChanged)
    Q_PROPERTY(int port READ port NOTIFY pairingInfoChanged)
    Q_PROPERTY(QString btAddress READ btAddress NOTIFY pairingInfoChanged)
    Q_PROPERTY(bool btAvailable READ btAvailable NOTIFY pairingInfoChanged)
    Q_PROPERTY(bool firewallConfigured READ firewallConfigured NOTIFY pairingInfoChanged)
    Q_PROPERTY(QString certFingerprint READ certFingerprint NOTIFY pairingInfoChanged)
    Q_PROPERTY(QString payloadJson READ payloadJson NOTIFY pairingInfoChanged)

public:
    explicit QrPairingHelper(QObject *parent = nullptr);

    QString deviceId() const { return m_deviceId; }
    QString deviceName() const { return m_deviceName; }
    QString lanIp() const { return m_lanIp; }
    int port() const { return m_port; }
    QString btAddress() const { return m_btAddress; }
    bool btAvailable() const { return !m_btAddress.isEmpty(); }
    bool firewallConfigured() const { return m_firewallConfigured; }
    QString certFingerprint() const { return m_certFingerprint; }
    QString payloadJson() const { return m_payloadJson; }

    Q_INVOKABLE void refresh();
    Q_INVOKABLE bool configureWindowsFirewall();
    QByteArray cachedPayloadUtf8() const;

    static QByteArray buildCompactPairingPayload(QString *outLanIp = nullptr,
                                                 QString *outBtAddress = nullptr,
                                                 QString *outDeviceId = nullptr,
                                                 QString *outDeviceName = nullptr,
                                                 QString *outCertFingerprint = nullptr,
                                                 int *outPort = nullptr);

Q_SIGNALS:
    void pairingInfoChanged();

private:
    mutable QMutex m_mutex;
    QString m_deviceId;
    QString m_deviceName;
    QString m_lanIp;
    int m_port = 1716;
    QString m_btAddress;
    bool m_firewallConfigured = true;
    QString m_certFingerprint;
    QString m_payloadJson;
    QByteArray m_payloadUtf8;
};

class QrCodeImageProvider : public QQuickImageProvider
{
public:
    explicit QrCodeImageProvider(QrPairingHelper *helper = nullptr);

    QImage requestImage(const QString &id, QSize *size, const QSize &requestedSize) override;

private:
    QPointer<QrPairingHelper> m_helper;
};

#endif // QRCODEIMAGEPROVIDER_H
