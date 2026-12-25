/*
 * SPDX-FileCopyrightText: 2015 Aleix Pol Gonzalez <aleixpol@kde.org>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtCore
import QtQuick.Controls as QQC2
import QtQuick.Layouts
import QtQuick.Dialogs
import QtQml.Models
import org.kde.kirigami as Kirigami
import org.kde.kdeconnect

Kirigami.ScrollablePage {
    id: root
    property QtObject currentDevice
    title: root.currentDevice ? root.currentDevice.name : ""

    BatteryInfo {
        id: batteryInfo
        device: root.currentDevice
    }

    ConnectivityInfo {
        id: connectivityInfo
        device: root.currentDevice
    }

    function openSettings()
    {
        for (let index = 0; index < pageStack.depth; ++index) {
            const page = pageStack.get(index);
            if (page.isPluginSettingsPage && page.device === currentDevice.id()) {
                pageStack.currentIndex = index;
                return page;
            }
        }

        return pageStack.push(
            Qt.resolvedUrl("PluginSettings.qml"),
            {device: currentDevice.id()}
        );
    }

    actions: [
        Kirigami.Action {
            icon.name: "network-disconnect"
            onTriggered: {
                root.currentDevice.unpair()
                pageStack.pop(0)
            }
            text: i18nd("kdeconnect-app", "Unpair")
            visible: root.currentDevice && root.currentDevice.isPaired
        },
        Kirigami.Action {
            icon.name: "hands-free"
            text: i18nd("kdeconnect-app", "Send Ping")
            visible: root.currentDevice && root.currentDevice.isPaired && root.currentDevice.isReachable
            onTriggered: {
                root.currentDevice.pluginCall("ping", "sendPing");
            }
        },
        Kirigami.Action {
            icon.name: "settings-configure"
            text: i18n("Plugin Settings")
            visible: root.currentDevice && root.currentDevice.isPaired && root.currentDevice.isReachable
            onTriggered: {
                root.openSettings();
            }
        }
    ]

    ListView {
        id: pluginsListView

        header: Item {
            width: ListView.view.width
            height: root.currentDevice && root.currentDevice.isPaired && root.currentDevice.isReachable ? glassCard.height + Kirigami.Units.largeSpacing * 2 : 0
            visible: height > 0

            Rectangle {
                id: glassCard
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: Kirigami.Units.largeSpacing
                }
                height: glassCol.implicitHeight + Kirigami.Units.largeSpacing * 2
                radius: 22
                color: Kirigami.Theme.backgroundColor.r < 0.5
                    ? Qt.rgba(36 / 255, 36 / 255, 39 / 255, 0.88)
                    : Qt.rgba(247 / 255, 244 / 255, 236 / 255, 0.92)
                border.width: 1
                border.color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)

                ColumnLayout {
                    id: glassCol
                    anchors {
                        left: parent.left
                        right: parent.right
                        top: parent.top
                        margins: Kirigami.Units.largeSpacing
                    }
                    spacing: Kirigami.Units.mediumSpacing

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: Kirigami.Units.smallSpacing
                        QQC2.Label {
                            text: root.currentDevice ? root.currentDevice.name : ""
                            font.bold: true
                            font.pixelSize: 18
                            elide: Text.ElideRight
                            Layout.fillWidth: true
                        }
                        Rectangle {
                            visible: batteryInfo.hasBattery && batteryInfo.charge >= 0
                            implicitHeight: 26
                            implicitWidth: batteryPillRow.implicitWidth + 16
                            radius: 13
                            color: Qt.rgba(52 / 255, 199 / 255, 89 / 255, 0.16)
                            border.width: 1
                            border.color: Qt.rgba(52 / 255, 199 / 255, 89 / 255, 0.35)

                            RowLayout {
                                id: batteryPillRow
                                anchors.centerIn: parent
                                spacing: 4
                                Kirigami.Icon {
                                    source: batteryInfo.iconName
                                    implicitWidth: 14
                                    implicitHeight: 14
                                }
                                QQC2.Label {
                                    text: batteryInfo.charge + "%"
                                    color: "#34C759"
                                    font.bold: true
                                    font.pixelSize: 12
                                }
                            }
                        }
                    }

                    // Nearby Beam Header (This PC <-> Target Device)
                    RowLayout {
                        Layout.fillWidth: true
                        spacing: Kirigami.Units.smallSpacing

                        Rectangle {
                            width: 40
                            height: 40
                            radius: 20
                            color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#2B2B2F" : "#E5DFD2"
                            border.width: 1.5
                            border.color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#3EC499" : "#2E9B77"
                            Kirigami.Icon {
                                anchors.centerIn: parent
                                source: "computer"
                                implicitWidth: 20
                                implicitHeight: 20
                            }
                        }

                        Item {
                            Layout.fillWidth: true
                            height: 24
                            Rectangle {
                                anchors.verticalCenter: parent.verticalCenter
                                anchors.left: parent.left
                                anchors.right: parent.right
                                height: 3
                                radius: 1.5
                                color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#3EC499" : "#2E9B77"
                                opacity: 0.7
                            }
                            Rectangle {
                                anchors.centerIn: parent
                                width: beamBadgeLbl.implicitWidth + 16
                                height: 22
                                radius: 11
                                color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#133429" : "#DDEEE7"
                                border.width: 1
                                border.color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#3EC499" : "#2E9B77"
                                QQC2.Label {
                                    id: beamBadgeLbl
                                    anchors.centerIn: parent
                                    text: "TLS BEAM"
                                    font.pixelSize: 10
                                    font.bold: true
                                    color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#C8F5E4" : "#0E3F2F"
                                }
                            }
                        }

                        Rectangle {
                            width: 42
                            height: 42
                            radius: 21
                            color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#133429" : "#DDEEE7"
                            border.width: 2
                            border.color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#3EC499" : "#2E9B77"
                            Kirigami.Icon {
                                anchors.centerIn: parent
                                source: root.currentDevice ? root.currentDevice.iconName : "smartphone"
                                implicitWidth: 22
                                implicitHeight: 22
                            }
                        }
                    }

                    // Material 3 Pill Action Bar
                    Rectangle {
                        Layout.fillWidth: true
                        implicitHeight: pillActionRow.implicitHeight + 12
                        radius: 26
                        color: Kirigami.Theme.backgroundColor.r < 0.5 ? "#1C1C1F" : "#E5DFD2"
                        border.width: 1
                        border.color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)

                        RowLayout {
                            id: pillActionRow
                            anchors {
                                left: parent.left
                                right: parent.right
                                verticalCenter: parent.verticalCenter
                                margins: 6
                            }
                            spacing: 6

                            QQC2.Button {
                                Layout.fillWidth: true
                                implicitHeight: 38
                                text: i18n("Send File")
                                icon.name: "document-share"
                                enabled: sharePlugin.loaded
                                onClicked: fileDialog.open()
                                background: Rectangle {
                                    radius: 19
                                    color: parent.pressed ? "#258565" : (parent.hovered ? "#34B087" : "#2E9B77")
                                }
                                contentItem: RowLayout {
                                    spacing: 6
                                    Item { Layout.fillWidth: true }
                                    Kirigami.Icon { source: "document-share"; implicitWidth: 16; implicitHeight: 16; color: "#FFFFFF" }
                                    QQC2.Label {
                                        text: i18n("Send File")
                                        color: "#FFFFFF"
                                        font.bold: true
                                        font.pixelSize: 12
                                        renderType: Text.QtRendering
                                        font.hintingPreference: Font.PreferNoHinting
                                    }
                                    Item { Layout.fillWidth: true }
                                }
                            }
                            QQC2.Button {
                                Layout.fillWidth: true
                                implicitHeight: 38
                                text: i18n("Clipboard")
                                icon.name: "klipper"
                                enabled: clipboardPlugin.loaded
                                onClicked: root.currentDevice.pluginCall("clipboard", "sendClipboard")
                                background: Rectangle {
                                    radius: 19
                                    color: parent.hovered ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08) : "transparent"
                                }
                                contentItem: RowLayout {
                                    spacing: 6
                                    Item { Layout.fillWidth: true }
                                    Kirigami.Icon { source: "klipper"; implicitWidth: 16; implicitHeight: 16 }
                                    QQC2.Label {
                                        text: i18n("Clipboard")
                                        font.weight: Font.SemiBold
                                        font.pixelSize: 12
                                        renderType: Text.QtRendering
                                        font.hintingPreference: Font.PreferNoHinting
                                    }
                                    Item { Layout.fillWidth: true }
                                }
                            }
                            QQC2.Button {
                                Layout.fillWidth: true
                                implicitHeight: 38
                                text: i18n("Ring")
                                icon.name: "irc-voice"
                                enabled: findmyphonePlugin.loaded
                                onClicked: root.currentDevice.pluginCall("findmyphone", "ring")
                                background: Rectangle {
                                    radius: 19
                                    color: parent.hovered ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08) : "transparent"
                                }
                                contentItem: RowLayout {
                                    spacing: 6
                                    Item { Layout.fillWidth: true }
                                    Kirigami.Icon { source: "irc-voice"; implicitWidth: 16; implicitHeight: 16 }
                                    QQC2.Label {
                                        text: i18n("Ring")
                                        font.weight: Font.SemiBold
                                        font.pixelSize: 12
                                        renderType: Text.QtRendering
                                        font.hintingPreference: Font.PreferNoHinting
                                    }
                                    Item { Layout.fillWidth: true }
                                }
                            }
                        }
                    }

                    // Screen Mirroring Segmented Control (Native Mirror | Pro Control scrcpy)
                    Rectangle {
                        Layout.fillWidth: true
                        implicitHeight: mirrorCol.implicitHeight + 16
                        radius: 14
                        color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.04)
                        border.width: 1
                        border.color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)

                        ColumnLayout {
                            id: mirrorCol
                            anchors {
                                left: parent.left
                                right: parent.right
                                top: parent.top
                                margins: 8
                            }
                            spacing: 6

                            RowLayout {
                                Layout.fillWidth: true
                                spacing: 6

                                QQC2.Button {
                                    Layout.fillWidth: true
                                    text: i18n("Native Mirror")
                                    icon.name: "video-display"
                                    highlighted: true
                                    enabled: root.currentDevice && root.currentDevice.isPluginEnabled("screenmirror")
                                    onClicked: root.currentDevice.pluginCall("screenmirror", "startMirror")
                                }
                                QQC2.Button {
                                    Layout.fillWidth: true
                                    text: i18n("Pro Control (scrcpy)")
                                    icon.name: "input-mouse"
                                    onClicked: {
                                        if (!scrcpyHelper.launch(root.currentDevice.name)) {
                                            scrcpyErrorMsg.visible = true
                                        } else {
                                            scrcpyErrorMsg.visible = false
                                        }
                                    }
                                }
                            }

                            Kirigami.InlineMessage {
                                id: scrcpyErrorMsg
                                Layout.fillWidth: true
                                type: Kirigami.MessageType.Warning
                                visible: false
                                showCloseButton: true
                                text: i18n("scrcpy was not found in PATH. Install scrcpy for Pro Control, or use Native Mirror.")
                            }

                            QQC2.Label {
                                Layout.fillWidth: true
                                text: i18n("Native Mirror: zero-setup view-only stream • Pro Control: full mouse & keyboard via scrcpy")
                                font.pixelSize: 11
                                opacity: 0.68
                                wrapMode: Text.WordWrap
                                horizontalAlignment: Text.AlignHCenter
                            }
                        }
                    }
                }
            }
        }

        section.property: "section"
        section.delegate: Kirigami.ListSectionHeader {
            width: ListView.view.width
            text: switch (section) {
                case "action":
                    return i18nc("@title:group device page section header", "Actions");
                case "control":
                    return i18nc("@title:group device page section header", "Controls");
                case "info":
                    return i18nc("@title:group device page section header", "Information");
            }
        }
        Accessible.role: Accessible.List

        model: DelegateModel{
            id: pluginModel
            model: pluginsListView.plugins
            groups: [
                DelegateModelGroup {name: "loadedPlugins"}
            ]
            filterOnGroup: "loadedPlugins"
            property int numberPluginsLoaded: pluginsListView.plugins.filter(plugin => !plugin.hidden && (plugin.loaded || plugin.section === "info")).length ?? 0
            onNumberPluginsLoadedChanged: update()

            function update() {
                for (let i = 0; i < items.count; ++i) {
                    let item = items.get(i);
                    item.inLoadedPlugins = !item.model.hidden && (item.model.loaded || (item.model.section === "info" && root.currentDevice.isPaired))
                }
            }

            delegate: QQC2.ItemDelegate {
                id: pluginDelegate
                text: Kirigami.MnemonicData.richTextLabel
                Accessible.name: Kirigami.MnemonicData.plainTextLabel ?? modelData.name // fallback needed for KF < 6.12
                Accessible.role: modelData.clickable ? Accessible.Button : Accessible.StaticText
                icon.name: modelData.iconName
                highlighted: modelData === sharePlugin && dropArea.containsDrag
                icon.color: "transparent"
                width: pluginsListView.width
                enabled: true
                hoverEnabled: modelData.clickable
                focusPolicy: modelData.clickable ? Qt.StrongFocus : Qt.NoFocus
                onClicked: {
                    if (modelData.clickable) {
                        modelData.onClick()
                    }
                }

                Kirigami.MnemonicData.enabled: modelData.clickable && visible
                Kirigami.MnemonicData.controlType: Kirigami.MnemonicData.MenuItem
                Kirigami.MnemonicData.label: modelData.name

                Shortcut {
                    sequence: pluginDelegate.Kirigami.MnemonicData.sequence
                    onActivated: clicked()
                }

                MouseArea {
                    anchors.fill: parent
                    visible: !modelData.clickable
                    enabled: visible
                    acceptedButtons: Qt.AllButtons
                    hoverEnabled: true
                    preventStealing: true
                }
            }
        }

        property list<QtObject> plugins: [
            PluginItem {
                name: i18nd("kdeconnect-app", "Multimedia control")
                interfaceFactory: MprisDbusInterfaceFactory
                component: "mpris.qml"
                pluginName: "mprisremote"
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Notifications")
                interfaceFactory: DeviceNotificationsDbusInterfaceFactory
                component: "NotificationPanel.qml"
                pluginName: "notifications"
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Remote input")
                interfaceFactory: RemoteControlDbusInterfaceFactory
                component: "mousepad.qml"
                pluginName: "remotecontrol"
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Run command")
                interfaceFactory: RemoteCommandsDbusInterfaceFactory
                component: "runcommand.qml"
                pluginName: "remotecommands"
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Presentation Remote")
                interfaceFactory: RemoteKeyboardDbusInterfaceFactory
                component: "presentationRemote.qml"
                pluginName: "remotecontrol"
                section: "control"
                device: root.currentDevice
                hidden: root.currentDevice.type === "phone" || root.currentDevice.type === "tablet"
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Volume control")
                interfaceFactory: RemoteSystemVolumeDbusInterfaceFactory
                component: "volume.qml"
                pluginName: "remotesystemvolume"
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                readonly property QtObject sms: SmsDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "sms"
                name: i18n("SMS Messages")
                onClick: () => sms.launchApp();
                section: "control"
                device: root.currentDevice
            },
            PluginItem {
                readonly property var lockIface: LockDeviceDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "lockdevice"
                name: lockIface.isLocked ? i18nd("kdeconnect-app", "Unlock") : i18nd("kdeconnect-app", "Lock")
                onClick: () => lockIface.isLocked = !lockIface.isLocked;
                section: "action"
                device: root.currentDevice
            },
            PluginItem {
                id: findmyphonePlugin
                readonly property var findmyphoneIface: FindMyPhoneDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "findmyphone"
                name: i18nd("kdeconnect-app", "Find Device")
                section: "action"
                onClick: () => findmyphoneIface.ring()
                device: root.currentDevice
            },
            PluginItem {
                id: clipboardPlugin
                readonly property var clipboardIface: ClipboardDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "clipboard"
                name: i18nd("kdeconnect-app", "Send Clipboard")
                onClick: () => clipboardIface.sendClipboard()
                section: "action"
                device: root.currentDevice
            },
            PluginItem {
                id: sharePlugin
                pluginName: "share"
                name: i18nd("kdeconnect-app", "Share File")
                onClick: () => fileDialog.open()
                section: "action"
                device: root.currentDevice
            },
            PluginItem {
                readonly property QtObject sftp: SftpDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "sftp"
                name: i18n("Browse this device")
                onClick: () => sftp.startBrowsing();
                section: "action"
                device: root.currentDevice
            },
            PluginItem {
                readonly property QtObject virtualMonitor: VirtualmonitorDbusInterfaceFactory.create(root.currentDevice.id())
                pluginName: "virtualmonitor"
                name: virtualMonitor.active ? i18n("Stop virtual monitor session") : i18n("Use device as an external monitor")
                onClick: () => {
                    if (virtualMonitor.active) {
                        virtualMonitor.stop();
                    } else {
                        virtualMonitor.requestVirtualMonitor();
                        if (virtualMonitor.lastError.length > 0) {
                            showPassiveNotification(virtualMonitor.lastError)
                        }
                    }
                }
                section: "action"
                device: root.currentDevice
            },
            PluginItem {
                pluginName: "battery"
                name: batteryInfo.displayString
                iconNameOverride: batteryInfo.iconName
                hidden: !batteryInfo.hasBattery
                section: "info"
                device: root.currentDevice
            },
            PluginItem {
                pluginName: "connectivity_report"
                name: connectivityInfo.displayString
                iconNameOverride: connectivityInfo.iconName
                hidden: !connectivityInfo.available
                section: "info"
                device: root.currentDevice
            },
            PluginItem {
                name: i18nd("kdeconnect-app", "Address: %1", root.currentDevice.connectionDescription)
                hidden: !root.currentDevice.isReachable
                section: "info"
                device: root.currentDevice
            }
        ]

        DropArea {
            id: dropArea
            parent: pluginsListView
            anchors.fill: parent
            enabled: sharePlugin.loaded
            onEntered: drag => drag.accepted = drag.hasUrls
            onDropped: drop => {
                fileDialog.shareIface.shareUrls(drop.urls)
                drop.accept(Qt.CopyAction)
            }

            Rectangle {
                anchors.fill: parent
                anchors.margins: Kirigami.Units.largeSpacing
                radius: 20
                visible: dropArea.containsDrag
                color: Qt.rgba(0.11, 0.53, 0.41, 0.16)
                border.width: 2
                border.color: Qt.rgba(0.29, 0.71, 0.58, 0.85)
                z: 10

                ColumnLayout {
                    anchors.centerIn: parent
                    spacing: Kirigami.Units.smallSpacing
                    Kirigami.Icon {
                        source: "document-send"
                        Layout.alignment: Qt.AlignHCenter
                        implicitWidth: Kirigami.Units.iconSizes.large
                        implicitHeight: Kirigami.Units.iconSizes.large
                    }
                    QQC2.Label {
                        text: i18nd("kdeconnect-app", "Drop to send to %1", root.currentDevice ? root.currentDevice.name : "Sync")
                        font.bold: true
                        font.pixelSize: 16
                        Layout.alignment: Qt.AlignHCenter
                    }
                }
            }
        }

        Kirigami.PlaceholderMessage {
            text: i18nd("kdeconnect-app", "This device is not paired.")
            anchors.centerIn: parent
            visible: root.currentDevice && root.currentDevice.isReachable && !root.currentDevice.isPaired && !root.currentDevice.isPairRequestedByPeer && !root.currentDevice.isPairRequested
            helpfulAction: Kirigami.Action {
                text: i18ndc("kdeconnect-app", "Request pairing with a given device", "Pair")
                icon.name:"network-connect"
                onTriggered: root.currentDevice.requestPairing()
            }
        }

        Kirigami.PlaceholderMessage {
            text: i18nd("kdeconnect-app", "Pair requested\nKey: " + root.currentDevice.verificationKey)
            anchors.centerIn: parent
            visible: root.currentDevice && root.currentDevice.isReachable && root.currentDevice.isPairRequested
            QQC2.BusyIndicator {
                Layout.alignment: Qt.AlignHCenter
            }
        }

        Kirigami.PlaceholderMessage {
            text: i18n("Pair requested\nKey: " + root.currentDevice.verificationKey)
            visible: root.currentDevice && root.currentDevice.isPairRequestedByPeer
            anchors.centerIn: parent
            spacing: Kirigami.Units.largeSpacing
            RowLayout {
                QQC2.Button {
                    text: i18nd("kdeconnect-app", "Accept")
                    icon.name:"dialog-ok"
                    onClicked: root.currentDevice.acceptPairing()
                }

                QQC2.Button {
                    text: i18nd("kdeconnect-app", "Reject")
                    icon.name:"dialog-cancel"
                    onClicked: root.currentDevice.cancelPairing()
                }
            }
        }

        Kirigami.PlaceholderMessage {
            visible: root.currentDevice && !root.currentDevice.isReachable
            text: i18nd("kdeconnect-app", "This device is not reachable")
            anchors.centerIn: parent
        }
    }

    FileDialog {
        id: fileDialog
        readonly property var shareIface: root.currentDevice ? ShareDbusInterfaceFactory.create(root.currentDevice.id()) : null
        title: i18nd("kdeconnect-app", "Please choose a file")
        currentFolder: StandardPaths.standardLocations(StandardPaths.HomeLocation)[0]
        fileMode: FileDialog.OpenFiles
        onAccepted: shareIface.shareUrls(fileDialog.selectedFiles)
    }
}
