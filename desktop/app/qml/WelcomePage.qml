/*
 * SPDX-FileCopyrightText: 2024 Darshan Phaldesai <dev.darshanphaldesai@gmail.org>
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtQuick.Controls as Controls
import QtQuick.Layouts
import org.kde.kirigami as Kirigami

Kirigami.ScrollablePage {
    id: root
    title: i18nc("@title", "Sync")

    ColumnLayout {
        width: parent.width
        spacing: Kirigami.Units.largeSpacing * 1.5

        Item { Layout.preferredHeight: Kirigami.Units.gridUnit }

        Image {
            source: "qrc:/icons/kdeconnect/kdeconnect.svg"
            sourceSize.width: 96
            sourceSize.height: 96
            width: 96
            height: 96
            fillMode: Image.PreserveAspectFit
            Layout.alignment: Qt.AlignHCenter
        }

        Kirigami.Heading {
            text: i18nc("@title", "Welcome to Sync")
            level: 1
            horizontalAlignment: Qt.AlignHCenter
            Layout.fillWidth: true
        }

        Controls.Label {
            text: i18nc("@info", "Select a paired device from the sidebar, or open Sync on your Android phone over the same Wi-Fi network.")
            horizontalAlignment: Qt.AlignHCenter
            wrapMode: Text.WordWrap
            opacity: 0.72
            Layout.fillWidth: true
            Layout.maximumWidth: 420
            Layout.alignment: Qt.AlignHCenter
        }

        Rectangle {
            Layout.fillWidth: true
            Layout.maximumWidth: 420
            Layout.alignment: Qt.AlignHCenter
            Layout.topMargin: Kirigami.Units.largeSpacing
            implicitHeight: cardCol.implicitHeight + Kirigami.Units.largeSpacing * 2
            radius: 20
            color: Qt.rgba(Kirigami.Theme.backgroundColor.r, Kirigami.Theme.backgroundColor.g, Kirigami.Theme.backgroundColor.b, 0.75)
            border.width: 1
            border.color: Qt.rgba(Kirigami.Theme.textColor.r, Kirigami.Theme.textColor.g, Kirigami.Theme.textColor.b, 0.12)

            ColumnLayout {
                id: cardCol
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: Kirigami.Units.largeSpacing
                }
                spacing: Kirigami.Units.mediumSpacing

                Controls.Label {
                    text: i18nc("@title", "Get Sync for Android")
                    font.bold: true
                    font.pixelSize: 15
                }

                Controls.Label {
                    text: i18nc("@info", "Download the matching Sync APK for wireless clipboard, file sharing, and screen mirroring.")
                    wrapMode: Text.WordWrap
                    opacity: 0.75
                    Layout.fillWidth: true
                }

                Controls.Button {
                    text: i18nc("@action:button", "Download Android APK")
                    Layout.fillWidth: true
                    onClicked: Qt.openUrlExternally("https://svishops.github.io/sync/")
                }
            }
        }
    }
}
