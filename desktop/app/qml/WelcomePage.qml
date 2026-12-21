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

Kirigami.Page {
    id: root
    title: i18nc("@title", "Sync")
    padding: 0

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    property int qrRevision: 1
    property string firewallStatusMessage: ""
    property bool firewallStatusError: false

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
                        text: i18nc("@info", "Scan the QR code below or select a device from the sidebar.")
                        font.pixelSize: 13
                        opacity: 0.72
                        wrapMode: Text.WordWrap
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
                                font.pixelSize: 11
                                font.family: "monospace"
                                opacity: 0.85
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
                                font.pixelSize: 11
                                font.family: "monospace"
                                opacity: qrPairingHelper.btAvailable ? 0.85 : 0.55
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
