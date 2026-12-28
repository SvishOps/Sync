/*
 * SPDX-FileCopyrightText: 2024 Darshan Phaldesai <dev.darshanphaldesai@gmail.com>
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtQuick.Controls as Controls
import QtQuick.Layouts
import org.kde.kirigami as Kirigami
import org.kde.kdeconnect

Kirigami.Page {
    id: root
    title: i18nc("@title", "Sync Beam")
    padding: 0

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color emeraldAccent: root.isDark ? "#3EC499" : "#2E9B77"
    readonly property color emeraldContainer: root.isDark ? "#133429" : "#DDEEE7"
    readonly property color pageBg: root.isDark ? "#161618" : "#ECE7DD"
    readonly property color cardBg: root.isDark ? "#242427" : "#F7F4EC"
    readonly property color bubbleBg: root.isDark ? "#2B2B2F" : "#FFFFFF"
    readonly property color borderSubtle: root.isDark ? Qt.rgba(1, 1, 1, 0.11) : Qt.rgba(0, 0, 0, 0.08)

    property int qrRevision: 1
    property string firewallStatusMessage: ""
    property bool firewallStatusError: false
    property int activeTab: 0
    property real beamPhase: 0.0

    NumberAnimation on beamPhase {
        from: 0.0
        to: 1.0
        duration: 2800
        loops: Animation.Infinite
        running: true
    }

    DevicesModel {
        id: radarDevicesModel
    }

    DevicesSortProxyModel {
        id: radarProxyModel
        sourceModel: radarDevicesModel
    }

    Connections {
        target: qrPairingHelper
        function onPairingInfoChanged() {
            root.qrRevision += 1
        }
    }

    background: Rectangle {
        color: root.pageBg
    }

    Flickable {
        id: mainScroll
        anchors.fill: parent
        contentWidth: width
        contentHeight: Math.max(height, contentCol.implicitHeight + 40)
        clip: true

        ColumnLayout {
            id: contentCol
            width: Math.min(parent.width - 40, 560)
            anchors.horizontalCenter: parent.horizontalCenter
            anchors.top: parent.top
            anchors.topMargin: 18
            spacing: 16

            // Compact SHAREit-style Sync Beam Radar (top ~1/3 of screen, works for PC<->PC, phone<->phone, PC<->phone)
            Rectangle {
                id: domeStage
                Layout.fillWidth: true
                implicitHeight: 232
                radius: 24
                clip: true
                color: root.cardBg
                border.width: 1
                border.color: root.borderSubtle

                readonly property real maxRadius: Math.min(width * 0.46, height - 42)
                readonly property real maxHorizOffset: Math.max(width / 2 - 42, 72)
                readonly property real domeCenterX: width / 2
                readonly property real domeCenterY: height - 38

                // 4 intense staggered dynamic radar beam waves (no static rings)
                Repeater {
                    model: 4
                    delegate: Item {
                        required property int index
                        readonly property real p: (root.beamPhase + index * 0.25) % 1.0
                        readonly property real fade: 1.0 - p
                        readonly property real ringRadius: 16 + p * (domeStage.maxRadius * 0.96)

                        // Soft wide emerald glow halo
                        Rectangle {
                            width: parent.ringRadius * 2
                            height: parent.ringRadius * 2
                            radius: parent.ringRadius
                            x: domeStage.domeCenterX - parent.ringRadius
                            y: domeStage.domeCenterY - parent.ringRadius
                            color: "transparent"
                            border.width: 9.0 - parent.p * 4.0
                            border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, parent.fade * 0.22)
                        }

                        // Bright crisp dynamic beam core
                        Rectangle {
                            width: parent.ringRadius * 2
                            height: parent.ringRadius * 2
                            radius: parent.ringRadius
                            x: domeStage.domeCenterX - parent.ringRadius
                            y: domeStage.domeCenterY - parent.ringRadius
                            color: "transparent"
                            border.width: 3.2 - parent.p * 1.6
                            border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, parent.fade * 0.78)
                        }
                    }
                }

                // Compact top-right status pill
                Rectangle {
                    anchors.top: parent.top
                    anchors.right: parent.right
                    anchors.margins: 12
                    implicitHeight: 22
                    implicitWidth: statusPillRow.implicitWidth + 14
                    radius: 11
                    color: root.emeraldContainer

                    RowLayout {
                        id: statusPillRow
                        anchors.centerIn: parent
                        spacing: 5
                        Rectangle {
                            width: 6
                            height: 6
                            radius: 3
                            color: bubbleRepeater.count > 0 ? root.emeraldAccent : "#F4B41A"
                        }
                        Controls.Label {
                            text: bubbleRepeater.count > 0
                                  ? i18nc("@info", "%1 Nearby", bubbleRepeater.count)
                                  : i18nc("@info", "Radar On")
                            font.pixelSize: 10
                            font.bold: true
                            color: root.isDark ? "#C8F5E4" : "#0E3F2F"
                        }
                    }
                }

                // Small SHAREit-style device bubbles popping up inside the radar range
                Item {
                    anchors.fill: parent

                    readonly property int maxDevices: Math.min(bubbleRepeater.count, 5)
                    readonly property var radarSlots: {
                        if (maxDevices === 0) return [[-32, 0.72]];
                        if (maxDevices === 1) return [[-142, 0.74], [-34, 0.72]];
                        if (maxDevices === 2) return [[-144, 0.76], [-94, 0.80], [-32, 0.72]];
                        if (maxDevices === 3) return [[-148, 0.78], [-108, 0.82], [-52, 0.74], [-24, 0.86]];
                        if (maxDevices === 4) return [[-150, 0.80], [-118, 0.72], [-84, 0.84], [-44, 0.74], [-22, 0.88]];
                        return [[-152, 0.82], [-122, 0.72], [-92, 0.84], [-58, 0.76], [-28, 0.84], [-142, 0.56]];
                    }

                    Repeater {
                        id: bubbleRepeater
                        model: radarProxyModel
                        delegate: Item {
                            visible: index < 5
                            width: 72
                            height: 54

                            readonly property var slot: index < parent.radarSlots.length ? parent.radarSlots[index] : [-90, 0.75]
                            readonly property real angleRad: slot[0] * Math.PI / 180.0
                            readonly property real ringR: domeStage.maxRadius * slot[1]
                            readonly property real clampedDx: Math.max(-domeStage.maxHorizOffset, Math.min(domeStage.maxHorizOffset, ringR * Math.cos(angleRad)))
                            x: domeStage.domeCenterX + clampedDx - width / 2
                            y: Math.max(10, domeStage.domeCenterY + ringR * Math.sin(angleRad) - 18)

                            readonly property bool isConnected: model.status === (DevicesModel.Reachable | DevicesModel.Paired)
                            readonly property bool isReachable: (model.status & DevicesModel.Reachable) !== 0
                            readonly property color ringColor: isConnected ? root.emeraldAccent : (isReachable ? "#F4B41A" : "#8E8E93")

                            scale: 0.4
                            Component.onCompleted: scale = 1.0
                            Behavior on scale {
                                NumberAnimation { duration: 320; easing.type: Easing.OutBack }
                            }

                            MouseArea {
                                anchors.fill: parent
                                cursorShape: Qt.PointingHandCursor
                                onClicked: {
                                    if (typeof applicationWindow === "function" && applicationWindow().openDevice) {
                                        applicationWindow().openDevice(model.device.id(), "")
                                    }
                                }
                            }

                            ColumnLayout {
                                anchors.top: parent.top
                                anchors.horizontalCenter: parent.horizontalCenter
                                width: parent.width
                                spacing: 2

                                Item {
                                    Layout.alignment: Qt.AlignHCenter
                                    width: 38
                                    height: 38

                                    Rectangle {
                                        anchors.centerIn: parent
                                        anchors.verticalCenterOffset: 2
                                        width: 36
                                        height: 36
                                        radius: 18
                                        color: Qt.rgba(0, 0, 0, root.isDark ? 0.35 : 0.08)
                                    }

                                    Rectangle {
                                        anchors.centerIn: parent
                                        width: 36
                                        height: 36
                                        radius: 18
                                        color: root.bubbleBg
                                        border.width: isConnected ? 1.6 : 1.2
                                        border.color: isConnected ? ringColor : root.borderSubtle

                                        Kirigami.Icon {
                                            anchors.centerIn: parent
                                            source: model.iconName
                                            implicitWidth: 16
                                            implicitHeight: 16
                                        }

                                        Rectangle {
                                            anchors.right: parent.right
                                            anchors.bottom: parent.bottom
                                            width: 10
                                            height: 10
                                            radius: 5
                                            color: root.bubbleBg
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 6.5
                                                height: 6.5
                                                radius: 3.25
                                                color: ringColor
                                            }
                                        }
                                    }
                                }

                                Controls.Label {
                                    Layout.fillWidth: true
                                    text: model.name
                                    font.pixelSize: 10
                                    font.weight: Font.SemiBold
                                    horizontalAlignment: Text.AlignHCenter
                                    elide: Text.ElideRight
                                    maximumLineCount: 1
                                }
                            }
                        }
                    }

                }

                // Compact centered radar icon + title at bottom core
                ColumnLayout {
                    anchors.horizontalCenter: parent.horizontalCenter
                    anchors.bottom: parent.bottom
                    anchors.bottomMargin: 12
                    spacing: 2

                    Kirigami.Icon {
                        Layout.alignment: Qt.AlignHCenter
                        source: "qrc:/icons/kdeconnect/ui/beam.svg"
                        isMask: true
                        color: root.emeraldAccent
                        implicitWidth: 30
                        implicitHeight: 30
                    }

                    Controls.Label {
                        Layout.alignment: Qt.AlignHCenter
                        text: i18nc("@title", "Sync Beam")
                        font.pixelSize: 13
                        font.bold: true
                    }
                }
            }

            // Pair via QR Code Card (Dual Wi-Fi + Bluetooth)
            Rectangle {
                id: qrCard
                Layout.fillWidth: true
                implicitHeight: qrCardCol.implicitHeight + 36
                radius: 24
                color: root.cardBg
                border.width: root.activeTab === 1 ? 1.5 : 1
                border.color: root.activeTab === 1 ? root.emeraldAccent : root.borderSubtle

                ColumnLayout {
                    id: qrCardCol
                    anchors {
                        left: parent.left
                        right: parent.right
                        top: parent.top
                        margins: 18
                    }
                    spacing: 12

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 10
                        Rectangle {
                            width: 9
                            height: 9
                            radius: 4.5
                            color: root.emeraldAccent
                        }
                        Controls.Label {
                            text: i18nc("@title", "Pair via QR Code")
                            font.bold: true
                            font.pixelSize: 15
                            Layout.fillWidth: true
                        }
                        Controls.ToolButton {
                            text: i18nc("@action:button", "Refresh")
                            display: Controls.AbstractButton.TextBesideIcon
                            icon.source: "qrc:/icons/kdeconnect/ui/refresh.svg"
                            icon.color: Kirigami.Theme.textColor
                            onClicked: qrPairingHelper.refresh()
                        }
                    }

                    Controls.Label {
                        text: i18nc("@info", "Open Sync on Android and tap \"Pair QR\" for instant Wi-Fi & Bluetooth pairing.")
                        font.pixelSize: 12
                        wrapMode: Text.WordWrap
                        opacity: 0.74
                        Layout.fillWidth: true
                    }

                    Rectangle {
                        Layout.alignment: Qt.AlignHCenter
                        width: 172
                        height: 172
                        radius: 16
                        color: "#FFFFFF"
                        border.width: 1
                        border.color: root.borderSubtle

                        Image {
                            id: qrImage
                            anchors.centerIn: parent
                            width: 154
                            height: 154
                            sourceSize.width: 154
                            sourceSize.height: 154
                            source: "image://qrcode/pair?rev=" + root.qrRevision
                            smooth: false
                            cache: false
                            fillMode: Image.PreserveAspectFit
                        }
                    }

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 8

                        Rectangle {
                            Layout.fillWidth: true
                            implicitHeight: 34
                            radius: 10
                            color: root.isDark ? Qt.rgba(1, 1, 1, 0.06) : Qt.rgba(0, 0, 0, 0.04)

                            Controls.Label {
                                anchors.fill: parent
                                anchors.leftMargin: 10
                                anchors.rightMargin: 10
                                horizontalAlignment: Text.AlignHCenter
                                verticalAlignment: Text.AlignVCenter
                                elide: Text.ElideRight
                                text: qrPairingHelper.lanIp.length > 0
                                      ? ("LAN: " + qrPairingHelper.lanIp + ":" + qrPairingHelper.port)
                                      : i18nc("@info", "LAN: No Wi-Fi/Ethernet IP")
                                font.pixelSize: 12
                                font.weight: Font.Medium
                                renderType: Text.QtRendering
                                font.hintingPreference: Font.PreferNoHinting
                                opacity: 0.88
                            }
                        }

                        Rectangle {
                            Layout.fillWidth: true
                            implicitHeight: 34
                            radius: 10
                            color: root.isDark ? Qt.rgba(1, 1, 1, 0.06) : Qt.rgba(0, 0, 0, 0.04)

                            Controls.Label {
                                anchors.fill: parent
                                anchors.leftMargin: 10
                                anchors.rightMargin: 10
                                horizontalAlignment: Text.AlignHCenter
                                verticalAlignment: Text.AlignVCenter
                                elide: Text.ElideRight
                                text: qrPairingHelper.btAvailable
                                      ? ("BT: " + qrPairingHelper.btAddress)
                                      : i18nc("@info", "BT: Unavailable")
                                font.pixelSize: 12
                                font.weight: Font.Medium
                                renderType: Text.QtRendering
                                font.hintingPreference: Font.PreferNoHinting
                                opacity: qrPairingHelper.btAvailable ? 0.88 : 0.58
                            }
                        }
                    }

                    Controls.Button {
                        id: firewallBtn
                        visible: Qt.platform.os === "windows" && !qrPairingHelper.firewallConfigured
                        text: i18nc("@action:button", "Fix Windows Access (Firewall + Bluetooth Power)")
                        Layout.fillWidth: true
                        implicitHeight: 36
                        onClicked: {
                            const ok = qrPairingHelper.configureWindowsFirewall()
                            if (ok) {
                                root.firewallStatusError = false
                                root.firewallStatusMessage = i18nc("@info", "Approve the UAC prompt to enable Firewall rules & keep Bluetooth awake.")
                            } else {
                                root.firewallStatusError = true
                                root.firewallStatusMessage = i18nc("@info", "Could not open elevation prompt. Run as Administrator.")
                            }
                        }

                        background: Rectangle {
                            radius: 12
                            color: firewallBtn.pressed
                                   ? Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.28)
                                   : (firewallBtn.hovered
                                      ? Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.20)
                                      : Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.12))
                            border.width: 1
                            border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.42)
                        }
                        contentItem: Controls.Label {
                            text: firewallBtn.text
                            font.pixelSize: 12
                            font.bold: true
                            horizontalAlignment: Text.AlignHCenter
                            verticalAlignment: Text.AlignVCenter
                        }
                    }

                    Controls.Label {
                        visible: root.firewallStatusMessage.length > 0
                        Layout.fillWidth: true
                        text: root.firewallStatusMessage
                        font.pixelSize: 11
                        wrapMode: Text.WordWrap
                        horizontalAlignment: Text.AlignHCenter
                        color: root.firewallStatusError ? "#E63946" : root.emeraldAccent
                    }
                }
            }
        }
    }

    // Floating Material 3 Pill Bar with attached central circular Pair QR button
    footer: Item {
        id: footerItem
        height: 82

        DBusProperty {
            id: linkProvidersProp
            object: DaemonDbusInterface
            read: "linkProviders"
            defaultValue: []
        }

        function isProviderEnabled(providerId) {
            const list = linkProvidersProp.value || [];
            for (let i = 0; i < list.length; ++i) {
                const parts = String(list[i]).split("|");
                if (parts.length >= 3 && parts[1] === providerId) {
                    return parts[2] === "enabled";
                }
            }
            return providerId === "lan";
        }

        readonly property bool lanEnabled: isProviderEnabled("lan")
        readonly property bool btEnabled: isProviderEnabled("bluetooth")
        readonly property string protocolMode: (lanEnabled && btEnabled) ? "auto" : (btEnabled ? "bt" : "lan")
        readonly property string protocolLabel: protocolMode === "bt"
                                                ? i18nc("@info", "Bluetooth")
                                                : (protocolMode === "lan" ? i18nc("@info", "LAN / Wi-Fi") : i18nc("@info", "Auto"))

        Rectangle {
            id: pillBarBg
            anchors.horizontalCenter: parent.horizontalCenter
            anchors.bottom: parent.bottom
            anchors.bottomMargin: 12
            width: Math.min(parent.width - 40, 440)
            height: 54
            radius: 27
            color: root.cardBg
            border.width: 1
            border.color: root.borderSubtle

            RowLayout {
                anchors.fill: parent
                anchors.leftMargin: 8
                anchors.rightMargin: 8
                spacing: 0

                // Left tab: Protocol switcher popup (Auto / Bluetooth / LAN)
                Item {
                    id: protocolTab
                    Layout.fillWidth: true
                    Layout.fillHeight: true

                    readonly property bool needsFix: Qt.platform.os === "windows" && !qrPairingHelper.firewallConfigured
                    readonly property bool allReady: qrPairingHelper.lanIp.length > 0 && qrPairingHelper.btAvailable && !needsFix

                    MouseArea {
                        id: protocolMa
                        anchors.fill: parent
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: {
                            qrPairingHelper.refresh();
                            protocolMenu.y = -protocolMenu.implicitHeight - 10;
                            protocolMenu.open();
                        }
                    }

                    Rectangle {
                        anchors.centerIn: parent
                        width: Math.min(parent.width - 8, 136)
                        height: 40
                        radius: 20
                        color: parent.needsFix
                               ? Qt.rgba(0.90, 0.22, 0.27, 0.16)
                               : (protocolMa.containsMouse || protocolMenu.opened
                                  ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)
                                  : root.emeraldContainer)

                        RowLayout {
                            anchors.centerIn: parent
                            spacing: 6
                            Rectangle {
                                width: 8
                                height: 8
                                radius: 4
                                color: parent.parent.needsFix ? "#E63946" : (parent.parent.allReady ? root.emeraldAccent : "#E5A93C")
                            }
                            Controls.Label {
                                text: footerItem.protocolLabel
                                font.pixelSize: 12
                                font.weight: Font.SemiBold
                                color: parent.parent.needsFix ? "#E63946" : root.emeraldAccent
                                elide: Text.ElideRight
                            }
                        }
                    }

                    Controls.Menu {
                        id: protocolMenu
                        x: 0
                        width: Math.max(196, protocolTab.width)

                        Controls.MenuItem {
                            text: (footerItem.protocolMode === "auto" ? "✓  " : "     ") + i18nc("@item:inmenu", "Auto (LAN > BT)")
                            onTriggered: {
                                DaemonDbusInterface.setLinkProviderState("lan", true);
                                DaemonDbusInterface.setLinkProviderState("bluetooth", true);
                                DaemonDbusInterface.forceOnNetworkChange();
                            }
                        }
                        Controls.MenuItem {
                            text: (footerItem.protocolMode === "bt" ? "✓  " : "     ") + i18nc("@item:inmenu", "Bluetooth Only")
                            onTriggered: {
                                DaemonDbusInterface.setLinkProviderState("lan", false);
                                DaemonDbusInterface.setLinkProviderState("bluetooth", true);
                                DaemonDbusInterface.forceOnNetworkChange();
                            }
                        }
                        Controls.MenuItem {
                            text: (footerItem.protocolMode === "lan" ? "✓  " : "     ") + i18nc("@item:inmenu", "LAN / Wi-Fi Only")
                            onTriggered: {
                                DaemonDbusInterface.setLinkProviderState("lan", true);
                                DaemonDbusInterface.setLinkProviderState("bluetooth", false);
                                DaemonDbusInterface.forceOnNetworkChange();
                            }
                        }
                        Controls.MenuSeparator {
                            visible: protocolTab.needsFix
                            height: visible ? implicitHeight : 0
                        }
                        Controls.MenuItem {
                            visible: protocolTab.needsFix
                            height: visible ? implicitHeight : 0
                            text: i18nc("@item:inmenu", "Fix Windows Access")
                            onTriggered: {
                                mainScroll.contentY = Math.max(0, qrCard.y - 16);
                            }
                        }
                    }
                }

                // Reserved space for attached central circular button
                Item {
                    Layout.preferredWidth: 76
                }

                // Right tab: Plugin Settings
                Item {
                    Layout.fillWidth: true
                    Layout.fillHeight: true

                    MouseArea {
                        id: settingsMa
                        anchors.fill: parent
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: {
                            let targetId = "";
                            for (let i = 0; i < devicesModel.count; ++i) {
                                const dev = devicesModel.getDevice(i);
                                if (!dev) {
                                    continue;
                                }
                                if (dev.isPaired && dev.isReachable) {
                                    targetId = dev.id();
                                    break;
                                }
                                if (dev.isPaired && targetId === "") {
                                    targetId = dev.id();
                                }
                            }
                            if (targetId.length > 0) {
                                pageStack.push(Qt.resolvedUrl("PluginSettings.qml"), {device: targetId});
                            } else {
                                applicationWindow().openSettings();
                            }
                        }
                    }

                    Rectangle {
                        anchors.centerIn: parent
                        width: Math.min(parent.width - 8, 128)
                        height: 40
                        radius: 20
                        color: settingsMa.containsMouse
                               ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.08)
                               : "transparent"

                        RowLayout {
                            anchors.centerIn: parent
                            spacing: 6
                            Kirigami.Icon {
                                source: "qrc:/icons/kdeconnect/ui/settings.svg"
                                isMask: true
                                color: settingsMa.containsMouse ? root.emeraldAccent : Kirigami.Theme.textColor
                                opacity: settingsMa.containsMouse ? 1.0 : 0.78
                                implicitWidth: 18
                                implicitHeight: 18
                            }
                            Controls.Label {
                                text: i18nc("@action:button", "Settings")
                                font.pixelSize: 12
                                font.weight: Font.Medium
                                color: settingsMa.containsMouse ? root.emeraldAccent : Kirigami.Theme.textColor
                                opacity: settingsMa.containsMouse ? 1.0 : 0.78
                            }
                        }
                    }
                }
            }
        }

        // Attached central circular button (Pair QR)
        Rectangle {
            id: centerQrCircle
            anchors.horizontalCenter: pillBarBg.horizontalCenter
            anchors.verticalCenter: pillBarBg.verticalCenter
            anchors.verticalCenterOffset: -6
            width: 66
            height: 66
            radius: 33
            color: qrCircleMa.pressed ? "#237D5F" : root.emeraldAccent
            border.width: 3
            border.color: root.pageBg

            MouseArea {
                id: qrCircleMa
                anchors.fill: parent
                hoverEnabled: true
                cursorShape: Qt.PointingHandCursor
                onClicked: {
                    root.activeTab = 1
                    qrPairingHelper.refresh()
                    mainScroll.contentY = Math.max(0, qrCard.y - 16)
                }
            }

            ColumnLayout {
                anchors.centerIn: parent
                spacing: 1
                Kirigami.Icon {
                    Layout.alignment: Qt.AlignHCenter
                    source: "qrc:/icons/kdeconnect/ui/qr.svg"
                    isMask: true
                    color: "#FFFFFF"
                    implicitWidth: 22
                    implicitHeight: 22
                }
                Controls.Label {
                    Layout.alignment: Qt.AlignHCenter
                    text: i18nc("@action:button", "Pair QR")
                    font.pixelSize: 9
                    font.bold: true
                    color: "#FFFFFF"
                }
            }
        }
    }
}
