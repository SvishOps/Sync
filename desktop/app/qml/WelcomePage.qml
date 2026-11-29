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

    background: Rectangle {
        gradient: Gradient {
            GradientStop { position: 0.0; color: root.isDark ? "#0D1117" : "#EEF2F7" }
            GradientStop { position: 0.55; color: root.isDark ? "#101B1A" : "#EAF3F0" }
            GradientStop { position: 1.0; color: root.isDark ? "#0B0F14" : "#F5F7FA" }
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
            anchors.topMargin: Math.max(36, (parent.height - implicitHeight) / 2 - 20)
            spacing: 16

            Rectangle {
                Layout.alignment: Qt.AlignHCenter
                width: 108
                height: 108
                radius: 28
                color: root.isDark ? Qt.rgba(1, 1, 1, 0.08) : Qt.rgba(1, 1, 1, 0.85)
                border.width: 1
                border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.14) : Qt.rgba(0, 0, 0, 0.06)

                Image {
                    anchors.centerIn: parent
                    source: "qrc:/icons/kdeconnect/kdeconnect.svg"
                    sourceSize.width: 82
                    sourceSize.height: 82
                    width: 82
                    height: 82
                    fillMode: Image.PreserveAspectFit
                }
            }

            Controls.Label {
                text: i18nc("@title", "Welcome to Sync")
                font.pixelSize: 28
                font.bold: true
                horizontalAlignment: Qt.AlignHCenter
                Layout.fillWidth: true
            }

            Controls.Label {
                text: i18nc("@info", "Select a paired device from the sidebar, or open Sync on your Android phone over the same Wi-Fi network.")
                font.pixelSize: 14
                horizontalAlignment: Qt.AlignHCenter
                wrapMode: Text.WordWrap
                opacity: 0.72
                Layout.fillWidth: true
            }

            Rectangle {
                Layout.fillWidth: true
                Layout.topMargin: 10
                implicitHeight: cardCol.implicitHeight + 36
                radius: 22
                color: root.isDark ? Qt.rgba(28 / 255, 32 / 255, 38 / 255, 0.78) : Qt.rgba(1, 1, 1, 0.84)
                border.width: 1
                border.color: root.isDark ? Qt.rgba(1, 1, 1, 0.12) : Qt.rgba(0, 0, 0, 0.07)

                ColumnLayout {
                    id: cardCol
                    anchors {
                        left: parent.left
                        right: parent.right
                        top: parent.top
                        margins: 18
                    }
                    spacing: 10

                    RowLayout {
                        spacing: 10
                        Rectangle {
                            width: 10
                            height: 10
                            radius: 5
                            color: "#49B694"
                        }
                        Controls.Label {
                            text: i18nc("@title", "Get Sync for Android")
                            font.bold: true
                            font.pixelSize: 15
                        }
                    }

                    Controls.Label {
                        text: i18nc("@info", "Download the matching Sync APK for wireless clipboard, file sharing, and screen mirroring.")
                        font.pixelSize: 13
                        wrapMode: Text.WordWrap
                        opacity: 0.74
                        Layout.fillWidth: true
                    }

                    Controls.Button {
                        id: downloadBtn
                        text: i18nc("@action:button", "Download Android APK")
                        Layout.fillWidth: true
                        Layout.topMargin: 4
                        implicitHeight: 40
                        onClicked: Qt.openUrlExternally("https://svishops.github.io/Sync/")

                        background: Rectangle {
                            radius: 12
                            color: downloadBtn.pressed ? "#0062CC" : (downloadBtn.hovered ? "#1A86FF" : "#007AFF")
                        }
                        contentItem: Controls.Label {
                            text: downloadBtn.text
                            color: "#FFFFFF"
                            font.bold: true
                            font.pixelSize: 13
                            horizontalAlignment: Text.AlignHCenter
                            verticalAlignment: Text.AlignVCenter
                        }
                    }
                }
            }
        }
    }
}
