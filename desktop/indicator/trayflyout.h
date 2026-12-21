/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

#pragma once

#include <QAbstractItemModel>
#include <QFrame>
#include <QPointer>
#include <QVBoxLayout>
#include <QWidget>

class DaemonDbusInterface;
class DeviceDbusInterface;

class TrayFlyout : public QWidget
{
    Q_OBJECT
public:
    explicit TrayFlyout(QAbstractItemModel *devicesModel, DaemonDbusInterface *daemonIface, QWidget *parent = nullptr);

    void toggleAtTray(const QRect &trayGeometry);
    void rebuild();

protected:
    bool event(QEvent *event) override;
    void paintEvent(QPaintEvent *event) override;
    void keyPressEvent(QKeyEvent *event) override;

private:
    QWidget *createDeviceCard(DeviceDbusInterface *device, bool isDark);
    void openMainApp();
    void applyThemeStyle();
    bool isDarkMode() const;

    QPointer<QAbstractItemModel> m_devicesModel;
    QPointer<DaemonDbusInterface> m_daemonIface;
    QVBoxLayout *m_cardsLayout = nullptr;
    QWidget *m_cardContainer = nullptr;
};
