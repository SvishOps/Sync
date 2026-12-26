/*
 * SPDX-FileCopyrightText: 2019 Nicolas Fella <nicolas.fella@gmx.de>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import org.kde.kdeconnect
import org.kde.kdeconnect as KDEConnect
import org.kde.kirigami as Kirigami

Kirigami.ScrollablePage {
    id: page

    required property var pluginInterface
    required property var device

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color emeraldAccent: page.isDark ? "#3EC499" : "#2E9B77"
    readonly property color emeraldContainer: page.isDark ? "#133429" : "#DDEEE7"
    readonly property color pageBg: page.isDark ? "#161618" : "#ECE7DD"
    readonly property color cardBg: page.isDark ? "#242427" : "#F7F4EC"
    readonly property color borderSubtle: page.isDark ? Qt.rgba(1, 1, 1, 0.10) : Qt.rgba(0, 0, 0, 0.08)

    title: i18nc("@title:window", "Notifications")

    background: Rectangle {
        color: page.pageBg
    }

    Kirigami.PlaceholderMessage {
        parent: page
        anchors.centerIn: parent
        width: parent.width - Kirigami.Units.gridUnit * 4
        visible: notificationsView.count === 0
        icon.name: "notifications"
        text: i18nc("@info:placeholder", "No notifications")
    }

    ListView {
        id: notificationsView
        spacing: 10
        topMargin: 14
        bottomMargin: 16
        leftMargin: 14
        rightMargin: 14
        clip: true

        model: KDEConnect.NotificationsModel {
            id: notificationsModel
            deviceId: device.id()
        }

        delegate: Item {
            id: listitem

            required property int index
            required property var model
            property bool replying: false

            width: ListView.view.width - 28
            height: cardRect.implicitHeight

            SequentialAnimation {
                id: dismissAnimation

                NumberAnimation {
                    target: listitem
                    property: "x"
                    to: listitem.LayoutMirroring.enabled ? -width : width
                    duration: Kirigami.Units.shortDuration
                }

                ScriptAction {
                    script: listitem.model.dbusInterface.dismiss()
                }
            }

            Rectangle {
                id: cardRect
                width: parent.width
                implicitHeight: cardCol.implicitHeight + 28
                radius: 18
                color: page.cardBg
                border.width: 1
                border.color: page.borderSubtle

                ColumnLayout {
                    id: cardCol
                    anchors {
                        left: parent.left
                        right: parent.right
                        top: parent.top
                        margins: 14
                    }
                    spacing: 8

                    // Header row: App badge + App Name + Reply/Dismiss action buttons
                    RowLayout {
                        Layout.fillWidth: true
                        spacing: 10

                        Rectangle {
                            width: 32
                            height: 32
                            radius: 16
                            color: page.emeraldContainer

                            Kirigami.Icon {
                                id: notificationIcon
                                anchors.centerIn: parent
                                source: listitem.model.appIcon
                                implicitWidth: 18
                                implicitHeight: 18
                            }
                        }

                        Label {
                            id: notificationAppName
                            Layout.fillWidth: true
                            text: listitem.model.appName
                            textFormat: Text.PlainText
                            font.pixelSize: 12
                            font.bold: true
                            opacity: 0.78
                            elide: Text.ElideRight
                            maximumLineCount: 1
                        }

                        ToolButton {
                            id: replyButton
                            visible: listitem.model.repliable
                            enabled: listitem.model.repliable && !listitem.replying
                            icon.name: "mail-reply-sender"
                            icon.width: 16
                            icon.height: 16
                            implicitWidth: 30
                            implicitHeight: 30
                            ToolTip.text: i18n("Reply")
                            ToolTip.visible: hovered
                            onClicked: {
                                listitem.replying = true;
                                replyTextField.forceActiveFocus();
                            }
                        }

                        ToolButton {
                            id: dismissButton
                            enabled: listitem.model.dismissable
                            icon.name: "window-close"
                            icon.width: 16
                            icon.height: 16
                            implicitWidth: 30
                            implicitHeight: 30
                            ToolTip.text: i18n("Dismiss")
                            ToolTip.visible: hovered
                            onClicked: dismissAnimation.start()
                        }
                    }

                    // Notification title
                    Kirigami.SelectableLabel {
                        text: listitem.model.title
                        textFormat: TextEdit.PlainText
                        visible: text.length > 0
                        font.pixelSize: 14
                        font.weight: Font.DemiBold
                        wrapMode: TextEdit.Wrap
                        Layout.fillWidth: true
                    }

                    // Notification body
                    Kirigami.SelectableLabel {
                        text: listitem.model.notitext
                        visible: text.length > 0
                        font.pixelSize: 13
                        opacity: 0.85
                        wrapMode: TextEdit.Wrap
                        Layout.fillWidth: true
                    }

                    // Inline reply area
                    RowLayout {
                        visible: listitem.replying
                        spacing: 8
                        Layout.topMargin: 4
                        Layout.fillWidth: true

                        ToolButton {
                            id: replyCancelButton
                            Layout.alignment: Qt.AlignVCenter
                            text: i18n("Cancel")
                            display: AbstractButton.IconOnly
                            icon.name: "dialog-cancel"
                            onClicked: {
                                replyTextField.text = "";
                                listitem.replying = false;
                            }
                            ToolTip.text: text
                            ToolTip.visible: hovered
                        }

                        TextArea {
                            id: replyTextField
                            placeholderText: i18nc("@info:placeholder", "Reply to %1…", listitem.model.appName)
                            wrapMode: TextEdit.Wrap
                            Layout.fillWidth: true
                            Keys.onPressed: (event) => {
                                if ((event.key === Qt.Key_Return || event.key === Qt.Key_Enter) && !(event.modifiers & Qt.ShiftModifier)) {
                                    replySendButton.clicked();
                                    event.accepted = true;
                                }
                                if (event.key === Qt.Key_Escape) {
                                    replyCancelButton.clicked();
                                    event.accepted = true;
                                }
                            }
                        }

                        Button {
                            id: replySendButton
                            Layout.alignment: Qt.AlignVCenter
                            text: i18n("Send")
                            enabled: replyTextField.text.length > 0
                            onClicked: {
                                listitem.model.dbusInterface.sendReply(replyTextField.text);
                                replyTextField.text = "";
                                listitem.replying = false;
                            }
                            background: Rectangle {
                                radius: 14
                                color: replySendButton.enabled ? page.emeraldAccent : Qt.rgba(0.5, 0.5, 0.5, 0.25)
                            }
                            contentItem: Label {
                                text: replySendButton.text
                                color: "#FFFFFF"
                                font.bold: true
                                font.pixelSize: 12
                                leftPadding: 10
                                rightPadding: 10
                                horizontalAlignment: Text.AlignHCenter
                                verticalAlignment: Text.AlignVCenter
                            }
                        }
                    }
                }
            }
        }
    }
}
