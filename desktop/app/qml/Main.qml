/*
 * SPDX-FileCopyrightText: 2015 Aleix Pol Gonzalez <aleixpol@kde.org>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtQuick.Controls as QQC2
import QtQuick.Layouts
import org.kde.kirigami as Kirigami
import org.kde.kdeconnect
import org.kde.config as KConfig

Kirigami.ApplicationWindow {
    id: root
    font.family: Qt.platform.os === "windows" ? "Segoe UI Variable Text" : "Inter"
    font.hintingPreference: Font.PreferNoHinting
    property int columnWidth: Kirigami.Units.gridUnit * 13

    property string pendingDeviceId
    property string pendingPluginConfig

    minimumWidth: Kirigami.Units.gridUnit * 15
    minimumHeight: Kirigami.Units.gridUnit * 15
    wideScreen: width > columnWidth * 5
    pageStack.globalToolBar.canContainHandles: true
    pageStack.globalToolBar.showNavigationButtons: applicationWindow().pageStack.currentIndex > 0 ? Kirigami.ApplicationHeaderStyle.ShowBackButton : 0

    KConfig.WindowStateSaver {
        configGroupName: "MainWindow"
    }

    Shortcut {
        sequences: [StandardKey.Quit]
        onActivated: root.close()
    }

    Component {
        id: deviceComp
        DevicePage {}
    }

    function openDevice(deviceId, pluginConfig) {
        if (devicesModel.busy) {
            root.pendingDeviceId = deviceId;
            root.pendingPluginConfig = pluginConfig;
            return;
        }

        root.pendingDeviceId = "";
        root.pendingPluginConfig = "";

        pageStack.clear();
        let device = devicesModel.deviceForId(deviceId);
        if (!device) {
            console.warn("Could not find", deviceId);
            return;
        }
        let devicePage = pageStack.push(deviceComp, {
            currentDevice: device
        });

        if (pluginConfig) {
            let settingsPage = devicePage.openSettings();
            settingsPage.openConfiguration(pluginConfig, pluginConfig)
        }
    }

    DevicesModel {
        id: devicesModel
        onBusyChanged: (busy) => {
            if (!busy && root.pendingDeviceId) {
                root.openDevice(root.pendingDeviceId, root.pendingPluginConfig);
            }
        }
    }

    globalDrawer: Kirigami.OverlayDrawer {
        id: drawer
        edge: Qt.application.layoutDirection === Qt.RightToLeft ? Qt.RightEdge : Qt.LeftEdge
        modal: Kirigami.Settings.isMobile || (applicationWindow().width < Kirigami.Units.gridUnit * 50 && !collapsed) // Only modal when not collapsed, otherwise collapsed won't show.
        width: Kirigami.Units.gridUnit * 16
        onModalChanged: drawerOpen = !modal

        Behavior on width {
            NumberAnimation {
                duration: Kirigami.Units.longDuration
                easing.type: Easing.InOutQuad
            }
        }
        Kirigami.Theme.colorSet: Kirigami.Theme.Window

        handleClosedIcon.source: modal ? null : "sidebar-expand-left"
        handleOpenIcon.source: modal ? null : "sidebar-collapse-left"
        handleClosedToolTip: i18nc("@action:button", "Open device list")
        handleOpenToolTip: i18nc("@action:button", "Close device list")
        handle.Accessible.name: drawerOpen ? handleOpenToolTip : handleClosedToolTip
        handleVisible: modal

        leftPadding: 0
        rightPadding: 0
        topPadding: 0
        bottomPadding: 0

        contentItem: ColumnLayout {
            spacing: 0
            Rectangle {
                Layout.fillWidth: true
                Layout.preferredHeight: pageStack.globalToolBar.preferredHeight + 8
                color: Qt.rgba(Kirigami.Theme.backgroundColor.r, Kirigami.Theme.backgroundColor.g, Kirigami.Theme.backgroundColor.b, 0.65)

                RowLayout {
                    anchors.fill: parent
                    anchors.leftMargin: Kirigami.Units.largeSpacing
                    anchors.rightMargin: Kirigami.Units.smallSpacing
                    spacing: Kirigami.Units.smallSpacing

                    Image {
                        source: "qrc:/icons/kdeconnect/kdeconnect.svg"
                        sourceSize.width: 26
                        sourceSize.height: 26
                        width: 26
                        height: 26
                        fillMode: Image.PreserveAspectFit
                    }

                    Kirigami.Heading {
                        text: i18nd("kdeconnect-app", "Sync")
                        font.bold: true
                        elide: Qt.ElideRight
                        Layout.fillWidth: true
                    }

                    QQC2.ToolButton {
                        text: i18nc("@action:button", "Pair New Device")
                        icon.name: 'view-barcode-qr'
                        display: QQC2.AbstractButton.IconOnly
                        Accessible.name: i18nc("@action:button accessible", "Pair New Device via QR")

                        QQC2.ToolTip.text: text
                        QQC2.ToolTip.delay: Kirigami.Units.toolTipDelay
                        QQC2.ToolTip.visible: hovered

                        onClicked: {
                            qrPairingHelper.refresh()
                            pageStack.clear()
                            pageStack.push(Qt.resolvedUrl("WelcomePage.qml"))
                            if (drawer.modal) {
                                drawer.close()
                            }
                        }
                    }

                    QQC2.ToolButton {
                        text: i18nc("@action:button", "Refresh")
                        icon.name: 'view-refresh-symbolic'
                        display: QQC2.AbstractButton.IconOnly
                        Accessible.name: i18nc("@action:button accessible", "Refresh Devices")

                        QQC2.ToolTip.text: text
                        QQC2.ToolTip.delay: Kirigami.Units.toolTipDelay
                        QQC2.ToolTip.visible: hovered

                        Keys.onDownPressed: event => {
                            devices.currentIndex = 0;
                            event.accepted = false
                        }
                        KeyNavigation.down: devices

                        onClicked: DaemonDbusInterface.forceOnNetworkChange()
                    }
                }
            }
            QQC2.ScrollView {
                Layout.fillWidth: true
                Layout.fillHeight: true
                ListView {
                    id: devices
                    Layout.fillWidth: true
                    clip: true
                    spacing: 6
                    topMargin: 8
                    leftMargin: 10
                    rightMargin: 10
                    activeFocusOnTab: true
                    keyNavigationEnabled: true
                    Accessible.role: Accessible.List

                    section {
                        property: "status"
                        delegate: QQC2.Label {
                            width: ListView.view.width - 20
                            leftPadding: 6
                            topPadding: 8
                            bottomPadding: 2
                            font.pixelSize: 11
                            font.bold: true
                            opacity: 0.55
                            text: switch (parseInt(section)) {
                            case DevicesModel.Paired:
                                return i18nd("kdeconnect-app", "REMEMBERED");
                            case DevicesModel.Reachable:
                                return i18nd("kdeconnect-app", "AVAILABLE");
                            case (DevicesModel.Reachable | DevicesModel.Paired):
                                return i18nd("kdeconnect-app", "CONNECTED");
                            }
                        }
                    }
                    Kirigami.PlaceholderMessage {
                        text: i18nd("kdeconnect-app", "No devices found")
                        icon.name: 'edit-none-symbolic'
                        anchors.centerIn: parent
                        width: parent.width - (Kirigami.Units.largeSpacing * 4)
                        visible: devices.count === 0 && !devicesModel.busy
                    }

                    QQC2.BusyIndicator {
                        anchors.centerIn: parent
                        visible: devicesModel.busy
                    }

                    model: DevicesSortProxyModel {
                        sourceModel: devicesModel
                    }
                    delegate: QQC2.ItemDelegate {
                        id: delegate
                        icon.name: iconName
                        text: Kirigami.MnemonicData.richTextLabel
                        Accessible.name: Kirigami.MnemonicData.plainTextLabel ?? model.name
                        width: ListView.view.width - 20
                        highlighted: (pageStack.items[0] as DevicePage)?.currentDevice === device
                        Accessible.role: Accessible.PageTab
                        Accessible.description: toolTip

                        Kirigami.MnemonicData.enabled: enabled && visible
                        Kirigami.MnemonicData.controlType: Kirigami.MnemonicData.MenuItem
                        Kirigami.MnemonicData.label: model.name

                        Shortcut {
                            sequence: delegate.Kirigami.MnemonicData.sequence
                            onActivated: clicked()
                        }

                        background: Rectangle {
                            radius: 14
                            color: delegate.highlighted
                                   ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.16)
                                   : (delegate.hovered
                                      ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.06)
                                      : Qt.rgba(Kirigami.Theme.backgroundColor.r, Kirigami.Theme.backgroundColor.g, Kirigami.Theme.backgroundColor.b, 0.55))
                            border.width: 1
                            border.color: delegate.highlighted
                                          ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.45)
                                          : Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)
                        }

                        contentItem: RowLayout {
                            spacing: 10
                            Rectangle {
                                width: 8
                                height: 8
                                radius: 4
                                color: {
                                    if (model.status === (DevicesModel.Reachable | DevicesModel.Paired)) return "#34C759" // Connected (Green)
                                    if (model.status === DevicesModel.Reachable) return "#FF9F0A" // Searching / Available (Amber)
                                    return "#8E8E93" // Offline (Gray)
                                }
                            }
                            Kirigami.Icon {
                                source: delegate.icon.name
                                implicitWidth: 24
                                implicitHeight: 24
                            }
                            ColumnLayout {
                                Layout.fillWidth: true
                                spacing: 1
                                QQC2.Label {
                                    text: delegate.text
                                    font.bold: true
                                    elide: Text.ElideRight
                                    Layout.fillWidth: true
                                }
                                QQC2.Label {
                                    text: toolTip
                                    font.pixelSize: 11
                                    opacity: 0.65
                                    elide: Text.ElideRight
                                    Layout.fillWidth: true
                                }
                            }
                        }

                        onClicked: {
                            pageStack.clear();
                            pageStack.push(deviceComp, {
                                currentDevice: device
                            });
                            if (drawer.modal) {
                                drawer.close();
                            }
                        }
                    }
                }
            }

            QQC2.ToolBar {
                Layout.fillWidth: true
                Layout.preferredHeight: pageStack.globalToolBar.preferredHeight
                position: QQC2.ToolBar.Footer

                background: Rectangle {
                    color: Qt.rgba(Kirigami.Theme.backgroundColor.r, Kirigami.Theme.backgroundColor.g, Kirigami.Theme.backgroundColor.b, 0.65)
                    Rectangle {
                        anchors.top: parent.top
                        anchors.left: parent.left
                        anchors.right: parent.right
                        height: 1
                        color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)
                    }
                }

                contentItem: RowLayout {
                    spacing: Kirigami.Units.smallSpacing
                    QQC2.Label {
                        text: announcedNameProperty.value
                        elide: Qt.ElideRight

                        Layout.fillWidth: true
                        Layout.leftMargin: Kirigami.Units.largeSpacing

                        DBusProperty {
                            id: announcedNameProperty
                            object: DaemonDbusInterface
                            read: "announcedName"
                            defaultValue: ""
                        }
                    }

                    QQC2.ToolButton {
                        text: i18nc("@action:button", "Settings")
                        icon.name: "settings-configure"
                        display: QQC2.AbstractButton.IconOnly

                        QQC2.ToolTip.text: text
                        QQC2.ToolTip.delay: Kirigami.Units.toolTipDelay
                        QQC2.ToolTip.visible: hovered

                        Keys.onUpPressed: event => {
                            devices.currentIndex = devices.count-1;
                            event.accepted = false; // Pass to KeyNavigation.up
                        }
                        KeyNavigation.up: devices

                        onClicked: pageStack.pushDialogLayer(Qt.resolvedUrl("Settings.qml"), {}, {
                            title: i18n("Settings")
                        })
                    }
                }
            }
        }
    }

    contextDrawer: Kirigami.ContextDrawer {
        id: contextDrawer
    }

    pageStack.initialPage: Qt.resolvedUrl("WelcomePage.qml")
    pageStack.Keys.onEscapePressed: {
        if (pageStack.currentIndex) {
            pageStack.removePage(pageStack.currentIndex)
        }
    }

    Component.onCompleted: devices.forceActiveFocus()
}
