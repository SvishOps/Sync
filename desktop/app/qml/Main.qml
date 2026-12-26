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

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color emeraldAccent: isDark ? "#3EC499" : "#2E9B77"
    readonly property color pageBgColor: isDark ? "#161618" : "#ECE7DD"
    readonly property color surfaceBgColor: isDark ? "#242427" : "#F7F4EC"
    readonly property color borderSubtleColor: isDark ? Qt.rgba(1, 1, 1, 0.10) : Qt.rgba(0, 0, 0, 0.08)

    property string pendingDeviceId
    property string pendingPluginConfig

    minimumWidth: Kirigami.Units.gridUnit * 15
    minimumHeight: Kirigami.Units.gridUnit * 15
    wideScreen: width > columnWidth * 5
    color: root.pageBgColor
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

    function openWelcome() {
        qrPairingHelper.refresh();
        pageStack.clear();
        pageStack.push(Qt.resolvedUrl("WelcomePage.qml"));
    }

    function openSettings() {
        pageStack.pushDialogLayer(Qt.resolvedUrl("Settings.qml"), {}, {
            title: i18n("Settings")
        });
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
        modal: Kirigami.Settings.isMobile || (applicationWindow().width < Kirigami.Units.gridUnit * 50 && !collapsed)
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

        background: Rectangle {
            color: root.isDark ? "#1C1C1F" : "#F3EFE6"
            Rectangle {
                anchors.top: parent.top
                anchors.bottom: parent.bottom
                anchors.right: parent.right
                width: 1
                color: root.borderSubtleColor
            }
        }

        contentItem: ColumnLayout {
            spacing: 0
            Rectangle {
                Layout.fillWidth: true
                Layout.preferredHeight: Math.max(44, pageStack.globalToolBar.preferredHeight)
                color: root.isDark ? "#202024" : "#ECE7DD"

                RowLayout {
                    anchors.fill: parent
                    anchors.leftMargin: 14
                    anchors.rightMargin: 10
                    spacing: 8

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
                        level: 4
                        elide: Text.ElideRight
                        Layout.fillWidth: true
                    }

                    QQC2.ToolButton {
                        id: pairQrBtn
                        text: i18nc("@action:button", "Pair New Device")
                        display: QQC2.AbstractButton.IconOnly
                        Accessible.name: i18nc("@action:button accessible", "Pair New Device via QR")
                        implicitWidth: 32
                        implicitHeight: 32

                        background: Rectangle {
                            radius: 10
                            color: pairQrBtn.pressed
                                   ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.22)
                                   : (pairQrBtn.hovered
                                      ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.12)
                                      : "transparent")
                        }

                        contentItem: Kirigami.Icon {
                            source: "qrc:/icons/kdeconnect/ui/qr.svg"
                            isMask: true
                            color: pairQrBtn.hovered ? root.emeraldAccent : Kirigami.Theme.textColor
                            implicitWidth: 18
                            implicitHeight: 18
                        }

                        QQC2.ToolTip.text: text
                        QQC2.ToolTip.delay: Kirigami.Units.toolTipDelay
                        QQC2.ToolTip.visible: hovered

                        onClicked: {
                            root.openWelcome()
                            if (drawer.modal) {
                                drawer.close()
                            }
                        }
                    }

                    QQC2.ToolButton {
                        id: refreshBtn
                        text: i18nc("@action:button", "Refresh")
                        display: QQC2.AbstractButton.IconOnly
                        Accessible.name: i18nc("@action:button accessible", "Refresh Devices")
                        implicitWidth: 32
                        implicitHeight: 32

                        background: Rectangle {
                            radius: 10
                            color: refreshBtn.pressed
                                   ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.22)
                                   : (refreshBtn.hovered
                                      ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.12)
                                      : "transparent")
                        }

                        contentItem: Kirigami.Icon {
                            source: "qrc:/icons/kdeconnect/ui/refresh.svg"
                            isMask: true
                            color: refreshBtn.hovered ? root.emeraldAccent : Kirigami.Theme.textColor
                            implicitWidth: 18
                            implicitHeight: 18
                        }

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

                Rectangle {
                    anchors.left: parent.left
                    anchors.right: parent.right
                    anchors.bottom: parent.bottom
                    height: 1
                    color: root.borderSubtleColor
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
                    bottomMargin: 8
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
                            topPadding: 10
                            bottomPadding: 4
                            font.pixelSize: 10
                            font.letterSpacing: 0.9
                            font.bold: true
                            color: switch (parseInt(section)) {
                            case (DevicesModel.Reachable | DevicesModel.Paired):
                                return root.emeraldAccent;
                            case DevicesModel.Reachable:
                                return "#D98200";
                            default:
                                return Kirigami.Theme.textColor;
                            }
                            opacity: parseInt(section) === DevicesModel.Paired ? 0.55 : 0.92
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
                        topPadding: 10
                        bottomPadding: 10
                        leftPadding: 12
                        rightPadding: 12

                        Kirigami.MnemonicData.enabled: enabled && visible
                        Kirigami.MnemonicData.controlType: Kirigami.MnemonicData.MenuItem
                        Kirigami.MnemonicData.label: model.name

                        Shortcut {
                            sequence: delegate.Kirigami.MnemonicData.sequence
                            onActivated: clicked()
                        }

                        background: Rectangle {
                            radius: 16
                            color: delegate.highlighted
                                   ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, root.isDark ? 0.22 : 0.16)
                                   : (delegate.down
                                      ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.14)
                                      : (delegate.hovered
                                         ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.06)
                                         : root.surfaceBgColor))
                            border.width: 1
                            border.color: delegate.highlighted
                                          ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.55)
                                          : root.borderSubtleColor
                        }

                        contentItem: RowLayout {
                            spacing: 10
                            Rectangle {
                                width: 8
                                height: 8
                                radius: 4
                                color: {
                                    if (model.status === (DevicesModel.Reachable | DevicesModel.Paired)) return "#2E9B77"
                                    if (model.status === DevicesModel.Reachable) return "#F4B41A"
                                    return "#8E8E93"
                                }
                            }
                            Kirigami.Icon {
                                source: delegate.icon.name
                                implicitWidth: 22
                                implicitHeight: 22
                            }
                            ColumnLayout {
                                Layout.fillWidth: true
                                spacing: 1
                                QQC2.Label {
                                    text: delegate.text
                                    font.bold: true
                                    font.pixelSize: 13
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
                Layout.preferredHeight: 46
                position: QQC2.ToolBar.Footer
                padding: 0
                leftPadding: 14
                rightPadding: 10

                background: Rectangle {
                    color: root.isDark ? "#202024" : "#ECE7DD"
                    Rectangle {
                        anchors.top: parent.top
                        anchors.left: parent.left
                        anchors.right: parent.right
                        height: 1
                        color: root.borderSubtleColor
                    }
                }

                contentItem: RowLayout {
                    spacing: 8
                    QQC2.Label {
                        text: announcedNameProperty.value
                        font.pixelSize: 12
                        font.weight: Font.Medium
                        elide: Text.ElideRight
                        Layout.fillWidth: true

                        DBusProperty {
                            id: announcedNameProperty
                            object: DaemonDbusInterface
                            read: "announcedName"
                            defaultValue: ""
                        }
                    }

                    QQC2.ToolButton {
                        id: settingsBtn
                        text: i18nc("@action:button", "Settings")
                        display: QQC2.AbstractButton.IconOnly
                        implicitWidth: 32
                        implicitHeight: 32

                        background: Rectangle {
                            radius: 10
                            color: settingsBtn.pressed
                                   ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.22)
                                   : (settingsBtn.hovered
                                      ? Qt.rgba(46 / 255, 155 / 255, 119 / 255, 0.12)
                                      : "transparent")
                        }

                        contentItem: Kirigami.Icon {
                            source: "qrc:/icons/kdeconnect/ui/settings.svg"
                            isMask: true
                            color: settingsBtn.hovered ? root.emeraldAccent : Kirigami.Theme.textColor
                            implicitWidth: 18
                            implicitHeight: 18
                        }

                        QQC2.ToolTip.text: text
                        QQC2.ToolTip.delay: Kirigami.Units.toolTipDelay
                        QQC2.ToolTip.visible: hovered

                        Keys.onUpPressed: event => {
                            devices.currentIndex = devices.count - 1;
                            event.accepted = false;
                        }
                        KeyNavigation.up: devices

                        onClicked: root.openSettings()
                    }
                }
            }
        }
    }

    contextDrawer: Kirigami.ContextDrawer {
        id: contextDrawer
        leftPadding: 8
        rightPadding: 8
        topPadding: 10
        bottomPadding: 10
        background: Rectangle {
            color: root.isDark ? "#1C1C1F" : "#F3EFE6"
            Rectangle {
                anchors.top: parent.top
                anchors.bottom: parent.bottom
                anchors.left: parent.left
                width: 1
                color: root.borderSubtleColor
            }
        }
    }

    pageStack.initialPage: Qt.resolvedUrl("WelcomePage.qml")
    pageStack.Keys.onEscapePressed: {
        if (pageStack.currentIndex) {
            pageStack.removePage(pageStack.currentIndex)
        }
    }

    Component.onCompleted: devices.forceActiveFocus()
}
