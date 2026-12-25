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
    title: i18nc("@title", "Sync")
    padding: 0

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color emeraldAccent: root.isDark ? "#3EC499" : "#2E9B77"
    readonly property color emeraldContainer: root.isDark ? "#133429" : "#DDEEE7"
    property int qrRevision: 1
    property string firewallStatusMessage: ""
    property bool firewallStatusError: false
    property real beamPhase: 0.0

    NumberAnimation on beamPhase {
        from: 0.0
        to: 1.0
        duration: 2200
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
        gradient: Gradient {
            GradientStop { position: 0.0; color: root.isDark ? "#161618" : "#EFEBE1" }
            GradientStop { position: 0.55; color: root.isDark ? "#19191B" : "#ECE7DD" }
            GradientStop { position: 1.0; color: root.isDark ? "#141416" : "#E6E0D3" }
        }
    }

    Flickable {
        anchors.fill: parent
        contentWidth: width
        contentHeight: Math.max(height, contentCol.implicitHeight + 64)
        clip: true

        ColumnLayout {
            id: contentCol
            width: Math.min(parent.width - 48, 460)
            anchors.horizontalCenter: parent.horizontalCenter
            anchors.top: parent.top
            anchors.topMargin: 20
            spacing: 12

            RowLayout {
                Layout.fillWidth: true
                spacing: 12

                Image {
                    source: "qrc:/icons/kdeconnect/kdeconnect.svg"
                    sourceSize.width: 48
                    sourceSize.height: 48
                    Layout.preferredWidth: 48
                    Layout.preferredHeight: 48
                    fillMode: Image.PreserveAspectFit
                }

                ColumnLayout {
                    Layout.fillWidth: true
                    spacing: 2
                    Controls.Label {
                        Layout.fillWidth: true
                        text: i18nc("@title", "Welcome to Sync")
                        font.pixelSize: 24
                        font.bold: true
                        wrapMode: Text.WordWrap
                    }
                    Controls.Label {
                        Layout.fillWidth: true
                        text: i18nc("@info", "Tap a nearby device bubble to beam files, or scan the QR code to pair.")
                        font.pixelSize: 13
                        opacity: 0.72
                        wrapMode: Text.WordWrap
                    }
                }
            }

            // Nearby Beam & Connected Device Bubbles (Material 3)
            Rectangle {
                Layout.fillWidth: true
                Layout.topMargin: 4
                implicitHeight: beamCardCol.implicitHeight + 36
                radius: 24
                color: root.isDark ? Qt.rgba(36 / 255, 36 / 255, 39 / 255, 0.90) : Qt.rgba(247 / 255, 244 / 255, 236 / 255, 0.94)
                border.width: 1
                border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.12) : Qt.rgba(0, 0, 0, 0.08)

                ColumnLayout {
                    id: beamCardCol
                    anchors {
                        left: parent.left
                        right: parent.right
                        top: parent.top
                        margins: 18
                    }
                    spacing: 12

                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 8
                        Rectangle {
                            width: 9
                            height: 9
                            radius: 4.5
                            color: root.emeraldAccent
                        }
                        Controls.Label {
                            text: i18nc("@title", "NEARBY BEAM")
                            font.bold: true
                            font.pixelSize: 11
                            font.letterSpacing: 1.1
                            color: root.emeraldAccent
                            Layout.fillWidth: true
                        }
                        Rectangle {
                            implicitHeight: 24
                            implicitWidth: radarStatusLbl.implicitWidth + 18
                            radius: 12
                            color: root.emeraldContainer
                            Controls.Label {
                                id: radarStatusLbl
                                anchors.centerIn: parent
                                text: bubbleRepeater.count > 0
                                      ? i18nc("@info", "%1 Nearby", bubbleRepeater.count)
                                      : i18nc("@info", "Scanning LAN")
                                font.pixelSize: 11
                                font.bold: true
                                color: root.isDark ? "#C8F5E4" : "#0E3F2F"
                            }
                        }
                    }

                    Flow {
                        Layout.fillWidth: true
                        spacing: 14
                        Layout.alignment: Qt.AlignHCenter

                        Repeater {
                            id: bubbleRepeater
                            model: radarProxyModel
                            delegate: Item {
                                width: 88
                                height: bubbleCol.implicitHeight + 8

                                readonly property bool isConnected: model.status === (DevicesModel.Reachable | DevicesModel.Paired)
                                readonly property bool isReachable: (model.status & DevicesModel.Reachable) !== 0
                                readonly property color ringColor: isConnected ? root.emeraldAccent : (isReachable ? "#E5A93C" : "#8E8E93")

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
                                    id: bubbleCol
                                    anchors.centerIn: parent
                                    width: parent.width
                                    spacing: 6

                                    Rectangle {
                                        Layout.alignment: Qt.AlignHCenter
                                        width: 56
                                        height: 56
                                        radius: 28
                                        color: isConnected ? root.emeraldContainer : (root.isDark ? "#2B2B2F" : "#E5DFD2")
                                        border.width: 2
                                        border.color: ringColor

                                        Kirigami.Icon {
                                            anchors.centerIn: parent
                                            source: model.iconName
                                            implicitWidth: 26
                                            implicitHeight: 26
                                        }

                                        Rectangle {
                                            anchors.right: parent.right
                                            anchors.bottom: parent.bottom
                                            width: 14
                                            height: 14
                                            radius: 7
                                            color: root.isDark ? "#242427" : "#F7F4EC"
                                            Rectangle {
                                                anchors.centerIn: parent
                                                width: 9
                                                height: 9
                                                radius: 4.5
                                                color: ringColor
                                            }
                                        }
                                    }

                                    Controls.Label {
                                        Layout.fillWidth: true
                                        text: model.name
                                        font.pixelSize: 12
                                        font.bold: true
                                        horizontalAlignment: Text.AlignHCenter
                                        wrapMode: Text.WordWrap
                                        maximumLineCount: 2
                                        elide: Text.ElideRight
                                    }
                                }
                            }
                        }
                    }

                    Controls.Label {
                        visible: bubbleRepeater.count === 0
                        Layout.fillWidth: true
                        text: i18nc("@info", "Looking for phones & PCs on your Wi-Fi...")
                        font.pixelSize: 12
                        opacity: 0.68
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
                    }

                    // Central Energy Beam
                    Item {
                        Layout.fillWidth: true
                        height: 56

                        Rectangle {
                            anchors.horizontalCenter: parent.horizontalCenter
                            anchors.top: parent.top
                            anchors.bottom: parent.bottom
                            width: 12
                            radius: 6
                            gradient: Gradient {
                                GradientStop { position: 0.0; color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.08) }
                                GradientStop { position: 0.5; color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.34) }
                                GradientStop { position: 1.0; color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.12) }
                            }
                        }

                        Rectangle {
                            anchors.horizontalCenter: parent.horizontalCenter
                            anchors.top: parent.top
                            anchors.bottom: parent.bottom
                            width: 3
                            radius: 1.5
                            color: root.emeraldAccent
                        }

                        Rectangle {
                            anchors.horizontalCenter: parent.horizontalCenter
                            y: (parent.height - height) * (1.0 - root.beamPhase)
                            width: 12
                            height: 12
                            radius: 6
                            color: "#FFFFFF"
                            border.width: 2.5
                            border.color: root.emeraldAccent
                        }
                    }

                    // Origin PC Pill
                    Rectangle {
                        Layout.alignment: Qt.AlignHCenter
                        implicitHeight: 30
                        implicitWidth: originRow.implicitWidth + 24
                        radius: 15
                        color: root.isDark ? "#2B2B2F" : "#E5DFD2"
                        border.width: 1
                        border.color: Qt.rgba(root.emeraldAccent.r, root.emeraldAccent.g, root.emeraldAccent.b, 0.45)

                        RowLayout {
                            id: originRow
                            anchors.centerIn: parent
                            spacing: 6
                            Rectangle {
                                width: 8
                                height: 8
                                radius: 4
                                color: root.emeraldAccent
                            }
                            Controls.Label {
                                text: i18nc("@info", "This PC • Ready to Beam")
                                font.pixelSize: 12
                                font.bold: true
                            }
                        }
                    }

                    // Material Pill Bar
                    Rectangle {
                        Layout.alignment: Qt.AlignHCenter
                        implicitHeight: 42
                        implicitWidth: pillRow.implicitWidth + 12
                        radius: 21
                        color: root.isDark ? "#1C1C1F" : "#E5DFD2"
                        border.width: 1
                        border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.10) : Qt.rgba(0, 0, 0, 0.08)

                        RowLayout {
                            id: pillRow
                            anchors.centerIn: parent
                            spacing: 4

                            Rectangle {
                                implicitHeight: 32
                                implicitWidth: beamPillLbl.implicitWidth + 24
                                radius: 16
                                color: root.emeraldContainer
                                Controls.Label {
                                    id: beamPillLbl
                                    anchors.centerIn: parent
                                    text: i18nc("@action:button", "Beam")
                                    font.pixelSize: 12
                                    font.bold: true
                                    color: root.isDark ? "#C8F5E4" : "#0E3F2F"
                                }
                            }

                            Controls.ToolButton {
                                text: i18nc("@action:button", "Scan")
                                icon.name: "view-refresh-symbolic"
                                display: Controls.AbstractButton.TextBesideIcon
                                onClicked: DaemonDbusInterface.forceOnNetworkChange()
                            }

                            Controls.ToolButton {
                                text: i18nc("@action:button", "New QR")
                                icon.name: "view-barcode-qr"
                                display: Controls.AbstractButton.TextBesideIcon
                                onClicked: qrPairingHelper.refresh()
                            }
                        }
                    }
                }
            }

            // Pair via QR Code Card (Dual Wi-Fi + Bluetooth) — placed first so it's visible immediately
            Rectangle {
                Layout.fillWidth: true
                Layout.topMargin: 4
                implicitHeight: qrCardCol.implicitHeight + 36
                radius: 20
                color: root.isDark ? Qt.rgba(36 / 255, 36 / 255, 39 / 255, 0.88) : Qt.rgba(247 / 255, 244 / 255, 236 / 255, 0.90)
                border.width: 1
                border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.12) : Qt.rgba(0, 0, 0, 0.07)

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
                            width: 10
                            height: 10
                            radius: 5
                            color: "#49B694"
                        }
                        Controls.Label {
                            text: i18nc("@title", "Pair via QR Code")
                            font.bold: true
                            font.pixelSize: 15
                            Layout.fillWidth: true
                        }
                        Controls.ToolButton {
                            text: i18nc("@action:button", "Refresh")
                            icon.name: "view-refresh-symbolic"
                            display: Controls.AbstractButton.TextBesideIcon
                            onClicked: qrPairingHelper.refresh()
                        }
                    }

                    Controls.Label {
                        text: i18nc("@info", "Open Sync on Android and tap \"Scan QR to Pair\" for instant Wi-Fi & Bluetooth pairing.")
                        font.pixelSize: 12
                        wrapMode: Text.WordWrap
                        opacity: 0.74
                        Layout.fillWidth: true
                    }

                    Rectangle {
                        Layout.alignment: Qt.AlignHCenter
                        width: 212
                        height: 212
                        radius: 16
                        color: "#FFFFFF"
                        border.width: 1
                        border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.16) : Qt.rgba(0, 0, 0, 0.08)

                        Image {
                            id: qrImage
                            anchors.centerIn: parent
                            width: 192
                            height: 192
                            sourceSize.width: 192
                            sourceSize.height: 192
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
                            implicitHeight: 32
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
                            implicitHeight: 32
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
                        implicitHeight: 34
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
                            radius: 10
                            color: firewallBtn.pressed ? Qt.rgba(0.29, 0.71, 0.58, 0.28) : Qt.rgba(0.29, 0.71, 0.58, 0.14)
                            border.width: 1
                            border.color: Qt.rgba(0.29, 0.71, 0.58, 0.4)
                        }
                        contentItem: Controls.Label {
                            text: firewallBtn.text
                            font.pixelSize: 11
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
                        color: root.firewallStatusError ? "#FF453A" : "#34C759"
                    }
                }
            }
        }
    }
}
