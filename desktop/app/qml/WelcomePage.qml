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

            // Larger multi-ring Sync Beam Radar Stage with smaller bubbles inside beam range
            Rectangle {
                id: domeStage
                Layout.fillWidth: true
                implicitHeight: 420
                radius: 28
                clip: true
                color: root.cardBg
                border.width: 1
                border.color: root.borderSubtle

                readonly property real maxRadius: Math.max(height - 8, 340)
                readonly property real maxHorizOffset: Math.max(width / 2 - 48, 80)
                readonly property real domeCenterX: width / 2
                readonly property real domeCenterY: height + 24

                // 5 layered concentric radar beam rings
                Repeater {
                    model: [1.00, 0.83, 0.66, 0.50, 0.34]
                    delegate: Rectangle {
                        required property int index
                        required property real modelData
                        readonly property real ringR: domeStage.maxRadius * modelData
                        width: ringR * 2
                        height: ringR * 2
                        radius: ringR
                        x: domeStage.domeCenterX - ringR
                        y: domeStage.domeCenterY - ringR
                        color: root.isDark
                               ? Qt.rgba(19 / 255, 52 / 255, 41 / 255, 0.14 + index * 0.08)
                               : Qt.rgba(221 / 255, 238 / 255, 231 / 255, 0.22 + index * 0.09)
                        border.width: 1.2
                        border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.10 + index * 0.03)
                    }
                }

                // 4 staggered expanding radar pulse beams
                Repeater {
                    model: 4
                    delegate: Rectangle {
                        required property int index
                        readonly property real p: (root.beamPhase + index * 0.25) % 1.0
                        readonly property real ringRadius: 26 + p * (domeStage.maxRadius * 0.88)
                        width: ringRadius * 2
                        height: ringRadius * 2
                        radius: ringRadius
                        x: domeStage.domeCenterX - ringRadius
                        y: (domeStage.height - 88) - ringRadius
                        color: "transparent"
                        border.width: 2.0 - p * 0.9
                        border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, (1.0 - p) * 0.28)
                    }
                }

                // Top-right status pill
                Rectangle {
                    anchors.top: parent.top
                    anchors.right: parent.right
                    anchors.margins: 16
                    implicitHeight: 26
                    implicitWidth: statusPillRow.implicitWidth + 18
                    radius: 13
                    color: root.emeraldContainer

                    RowLayout {
                        id: statusPillRow
                        anchors.centerIn: parent
                        spacing: 6
                        Rectangle {
                            width: 7
                            height: 7
                            radius: 3.5
                            color: bubbleRepeater.count > 0 ? root.emeraldAccent : "#F4B41A"
                        }
                        Controls.Label {
                            text: bubbleRepeater.count > 0
                                  ? i18nc("@info", "%1 In Range", bubbleRepeater.count)
                                  : i18nc("@info", "Radar Active")
                            font.pixelSize: 11
                            font.bold: true
                            color: root.isDark ? "#C8F5E4" : "#0E3F2F"
                        }
                    }
                }

                // Smaller device bubbles popping up inside the radar beam rings
                Item {
                    anchors.fill: parent

                    readonly property int maxDevices: Math.min(bubbleRepeater.count, 5)
                    // [angleDeg, radiusFactor] scattered inside the radar rings
                    readonly property var radarSlots: {
                        if (maxDevices === 0) return [[-62, 0.66]];
                        if (maxDevices === 1) return [[-122, 0.66], [-58, 0.66]];
                        if (maxDevices === 2) return [[-124, 0.68], [-84, 0.82], [-54, 0.65]];
                        if (maxDevices === 3) return [[-130, 0.72], [-94, 0.84], [-60, 0.64], [-44, 0.83]];
                        if (maxDevices === 4) return [[-136, 0.76], [-106, 0.84], [-74, 0.82], [-54, 0.62], [-122, 0.58]];
                        return [[-136, 0.78], [-106, 0.85], [-74, 0.83], [-52, 0.64], [-124, 0.60], [-42, 0.82]];
                    }

                    Repeater {
                        id: bubbleRepeater
                        model: radarProxyModel
                        delegate: Item {
                            visible: index < 5
                            width: 84
                            height: 74

                            readonly property var slot: index < parent.radarSlots.length ? parent.radarSlots[index] : [-90, 0.75]
                            readonly property real angleRad: slot[0] * Math.PI / 180.0
                            readonly property real ringR: domeStage.maxRadius * slot[1]
                            readonly property real rawDx: ringR * Math.cos(angleRad)
                            readonly property real clampedDx: Math.max(-domeStage.maxHorizOffset, Math.min(domeStage.maxHorizOffset, rawDx))
                            x: domeStage.domeCenterX + clampedDx - width / 2
                            y: domeStage.domeCenterY + ringR * Math.sin(angleRad) - 23

                            readonly property bool isConnected: model.status === (DevicesModel.Reachable | DevicesModel.Paired)
                            readonly property bool isReachable: (model.status & DevicesModel.Reachable) !== 0
                            readonly property color ringColor: isConnected ? root.emeraldAccent : (isReachable ? "#F4B41A" : "#8E8E93")

                            scale: 0.4
                            Component.onCompleted: scale = 1.0
                            Behavior on scale {
                                NumberAnimation { duration: 360; easing.type: Easing.OutBack }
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
                                spacing: 4

                                Item {
                                    Layout.alignment: Qt.AlignHCenter
                                    width: 50
                                    height: 50

                                    Rectangle {
                                        anchors.centerIn: parent
                                        anchors.verticalCenterOffset: 2
                                        width: 48
                                        height: 48
                                        radius: 24
                                        color: Qt.rgba(0, 0, 0, root.isDark ? 0.35 : 0.08)
                                    }

                                    Rectangle {
                                        anchors.centerIn: parent
                                        width: 46
                                        height: 46
                                        radius: 23
                                        color: root.bubbleBg
                                        border.width: isConnected ? 1.8 : 1.4
                                        border.color: isConnected ? ringColor : root.borderSubtle

                                        Kirigami.Icon {
                                            anchors.centerIn: parent
                                            source: model.iconName
                                            implicitWidth: 20
                                            implicitHeight: 20
                                        }

                                        Rectangle {
                                            anchors.right: parent.right
                                            anchors.bottom: parent.bottom
                                            width: 12
                                            height: 12
                                            radius: 6
                                            color: root.bubbleBg
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 8
                                                height: 8
                                                radius: 4
                                                color: ringColor
                                            }
                                        }
                                    }
                                }

                                Controls.Label {
                                    Layout.fillWidth: true
                                    text: model.name
                                    font.pixelSize: 11
                                    font.weight: Font.SemiBold
                                    horizontalAlignment: Text.AlignHCenter
                                    elide: Text.ElideRight
                                    maximumLineCount: 1
                                }
                            }
                        }
                    }

                    // Compact "+" Pair QR bubble inside the radar range
                    Item {
                        width: 84
                        height: 74
                        readonly property int slotIdx: parent.radarSlots.length - 1
                        readonly property var slot: slotIdx >= 0 ? parent.radarSlots[slotIdx] : [-62, 0.66]
                        readonly property real angleRad: slot[0] * Math.PI / 180.0
                        readonly property real ringR: domeStage.maxRadius * slot[1]
                        readonly property real rawDx: ringR * Math.cos(angleRad)
                        readonly property real clampedDx: Math.max(-domeStage.maxHorizOffset, Math.min(domeStage.maxHorizOffset, rawDx))
                        x: domeStage.domeCenterX + clampedDx - width / 2
                        y: domeStage.domeCenterY + ringR * Math.sin(angleRad) - 23

                        MouseArea {
                            anchors.fill: parent
                            cursorShape: Qt.PointingHandCursor
                            onClicked: {
                                root.activeTab = 1
                                qrPairingHelper.refresh()
                                mainScroll.contentY = Math.max(0, qrCard.y - 16)
                            }
                        }

                        ColumnLayout {
                            anchors.top: parent.top
                            anchors.horizontalCenter: parent.horizontalCenter
                            width: parent.width
                            spacing: 4

                            Item {
                                Layout.alignment: Qt.AlignHCenter
                                width: 50
                                height: 50

                                Rectangle {
                                    anchors.centerIn: parent
                                    anchors.verticalCenterOffset: 2
                                    width: 48
                                    height: 48
                                    radius: 24
                                    color: Qt.rgba(0, 0, 0, root.isDark ? 0.35 : 0.08)
                                }

                                Rectangle {
                                    anchors.centerIn: parent
                                    width: 46
                                    height: 46
                                    radius: 23
                                    color: root.bubbleBg
                                    border.width: 1.5
                                    border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.45)

                                    Kirigami.Icon {
                                        anchors.centerIn: parent
                                        source: "qrc:/icons/kdeconnect/ui/add-plus.svg"
                                        isMask: true
                                        color: root.emeraldAccent
                                        implicitWidth: 20
                                        implicitHeight: 20
                                    }
                                }
                            }

                            Controls.Label {
                                Layout.fillWidth: true
                                text: i18nc("@action:button", "Pair QR")
                                font.pixelSize: 11
                                font.weight: Font.SemiBold
                                opacity: 0.78
                                horizontalAlignment: Text.AlignHCenter
                            }
                        }
                    }
                }

                // Centered Emerald Beam/Radar Icon + Title + Subtitle inside the core
                ColumnLayout {
                    anchors.horizontalCenter: parent.horizontalCenter
                    anchors.bottom: parent.bottom
                    anchors.bottomMargin: 20
                    width: parent.width - 48
                    spacing: 4

                    Kirigami.Icon {
                        Layout.alignment: Qt.AlignHCenter
                        source: "qrc:/icons/kdeconnect/ui/beam.svg"
                        isMask: true
                        color: root.emeraldAccent
                        implicitWidth: 42
                        implicitHeight: 42
                    }

                    Controls.Label {
                        Layout.fillWidth: true
                        Layout.topMargin: 4
                        text: i18nc("@title", "Sync Beam")
                        font.pixelSize: 20
                        font.bold: true
                        horizontalAlignment: Text.AlignHCenter
                    }

                    Controls.Label {
                        Layout.fillWidth: true
                        text: bubbleRepeater.count > 0
                              ? i18nc("@info", "Click any device in radar range to beam")
                              : i18nc("@info", "Scanning nearby Wi-Fi & Bluetooth • Click + to pair")
                        font.pixelSize: 12
                        opacity: 0.70
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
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
                        width: 204
                        height: 204
                        radius: 18
                        color: "#FFFFFF"
                        border.width: 1
                        border.color: root.borderSubtle

                        Image {
                            id: qrImage
                            anchors.centerIn: parent
                            width: 184
                            height: 184
                            sourceSize.width: 184
                            sourceSize.height: 184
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
                        visible: Qt.platform.os === "windows"
                        text: i18nc("@action:button", "Allow Windows Firewall (Ports 1714–1764)")
                        Layout.fillWidth: true
                        implicitHeight: 36
                        onClicked: {
                            const ok = qrPairingHelper.configureWindowsFirewall()
                            if (ok) {
                                root.firewallStatusError = false
                                root.firewallStatusMessage = i18nc("@info", "Firewall elevation prompt opened — approve UAC to apply rules.")
                            } else {
                                root.firewallStatusError = true
                                root.firewallStatusMessage = i18nc("@info", "Could not open Windows Firewall prompt. Run as Administrator.")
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

    // Material 3 Bottom Pill Navigation Bar
    footer: Rectangle {
        height: 74
        color: root.cardBg

        Rectangle {
            anchors.top: parent.top
            anchors.left: parent.left
            anchors.right: parent.right
            height: 1
            color: root.borderSubtle
        }

        RowLayout {
            anchors.fill: parent
            anchors.leftMargin: 16
            anchors.rightMargin: 16
            spacing: 8

            Repeater {
                model: [
                    { label: i18nc("@action:button", "Beam"), icon: "qrc:/icons/kdeconnect/ui/beam.svg" },
                    { label: i18nc("@action:button", "Pair QR"), icon: "qrc:/icons/kdeconnect/ui/qr.svg" },
                    { label: i18nc("@action:button", "Scan"), icon: "qrc:/icons/kdeconnect/ui/refresh.svg" },
                    { label: i18nc("@action:button", "Settings"), icon: "qrc:/icons/kdeconnect/ui/settings.svg" }
                ]
                delegate: Item {
                    required property int index
                    required property var modelData
                    readonly property bool isSelected: root.activeTab === index
                    Layout.fillWidth: true
                    Layout.fillHeight: true

                    MouseArea {
                        id: tabMa
                        anchors.fill: parent
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: {
                            if (index === 0) {
                                root.activeTab = 0
                                mainScroll.contentY = 0
                            } else if (index === 1) {
                                root.activeTab = 1
                                qrPairingHelper.refresh()
                                mainScroll.contentY = Math.max(0, qrCard.y - 16)
                            } else if (index === 2) {
                                root.activeTab = 2
                                DaemonDbusInterface.forceOnNetworkChange()
                            } else if (index === 3) {
                                if (typeof applicationWindow === "function" && applicationWindow().openSettings) {
                                    applicationWindow().openSettings()
                                }
                            }
                        }
                    }

                    ColumnLayout {
                        anchors.centerIn: parent
                        spacing: 4

                        Rectangle {
                            Layout.alignment: Qt.AlignHCenter
                            width: 60
                            height: 30
                            radius: 15
                            color: isSelected
                                   ? root.emeraldContainer
                                   : (tabMa.containsMouse
                                      ? Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.06)
                                      : "transparent")

                            Kirigami.Icon {
                                anchors.centerIn: parent
                                source: modelData.icon
                                isMask: true
                                color: isSelected ? root.emeraldAccent : Kirigami.Theme.textColor
                                opacity: isSelected ? 1.0 : 0.72
                                implicitWidth: 20
                                implicitHeight: 20
                            }
                        }

                        Controls.Label {
                            Layout.alignment: Qt.AlignHCenter
                            text: modelData.label
                            font.pixelSize: 11
                            font.weight: isSelected ? Font.Bold : Font.Medium
                            opacity: isSelected ? 1.0 : 0.72
                        }
                    }
                }
            }
        }
    }
}
