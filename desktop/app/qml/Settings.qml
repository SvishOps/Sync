// SPDX-FileCopyrightText: 2022 Carl Schwan <carl@carlschwan.eu>
// SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL

import QtQuick
import QtQuick.Controls as QQC2
import QtQuick.Layouts
import org.kde.kirigami as Kirigami
import org.kde.kirigamiaddons.formcard as FormCard
import org.kde.kdeconnect
import org.kde.kdeconnect.app

Kirigami.ScrollablePage
{
    id: page
    title: i18nc("@title:window", "Settings")

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color pageBg: isDark ? "#161618" : "#ECE7DD"
    readonly property color cardBg: isDark ? "#242427" : "#F7F4EC"
    readonly property color borderSubtle: isDark ? Qt.rgba(1, 1, 1, 0.10) : Qt.rgba(0, 0, 0, 0.08)
    readonly property color emeraldAccent: isDark ? "#3EC499" : "#2E9B77"

    padding: 0
    leftPadding: 18
    rightPadding: 18
    topPadding: 14
    bottomPadding: 18

    background: Rectangle {
        color: page.pageBg
    }

    ColumnLayout
    {
        width: parent.width
        spacing: 12

        // Device Identity Card
        Rectangle {
            Layout.fillWidth: true
            implicitHeight: identityCol.implicitHeight + 28
            radius: 18
            color: page.cardBg
            border.width: 1
            border.color: page.borderSubtle

            ColumnLayout {
                id: identityCol
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: 14
                }
                spacing: 8

                QQC2.Label {
                    text: i18n("DEVICE NAME")
                    font.pixelSize: 10
                    font.bold: true
                    font.letterSpacing: 0.9
                    opacity: 0.6
                }

                QQC2.TextField {
                    id: deviceNameField
                    Layout.fillWidth: true
                    text: announcedNameProperty.value
                    placeholderText: i18n("Enter device name")
                    font.pixelSize: 13
                    leftPadding: 12
                    rightPadding: 12
                    topPadding: 8
                    bottomPadding: 8
                    onAccepted: {
                        if (text.trim().length > 0) {
                            DaemonDbusInterface.setAnnouncedName(text.trim());
                        }
                    }
                    onEditingFinished: {
                        if (text.trim().length > 0) {
                            DaemonDbusInterface.setAnnouncedName(text.trim());
                        }
                    }

                    background: Rectangle {
                        radius: 12
                        color: page.isDark ? "#1C1C1F" : "#FFFFFF"
                        border.width: deviceNameField.activeFocus ? 1.5 : 1
                        border.color: deviceNameField.activeFocus ? page.emeraldAccent : page.borderSubtle
                    }

                    DBusProperty {
                        id: announcedNameProperty
                        object: DaemonDbusInterface
                        read: "announcedName"
                        defaultValue: ""
                    }
                }
            }
        }

        // Connections Card (Wi-Fi / LAN & Bluetooth)
        Rectangle {
            Layout.fillWidth: true
            implicitHeight: connCol.implicitHeight + 28
            radius: 18
            color: page.cardBg
            border.width: 1
            border.color: page.borderSubtle

            DBusProperty {
                id: linkProvidersProperty
                object: DaemonDbusInterface
                read: "linkProviders"
                defaultValue: []
            }

            ColumnLayout {
                id: connCol
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: 14
                }
                spacing: 8

                QQC2.Label {
                    text: i18n("CONNECTIONS")
                    font.pixelSize: 10
                    font.bold: true
                    font.letterSpacing: 0.9
                    opacity: 0.6
                }

                Repeater {
                    model: linkProvidersProperty.value

                    QQC2.CheckDelegate {
                        required property string modelData
                        readonly property string displayName: modelData.split('|')[0]
                        readonly property string internalName: modelData.split('|')[1]

                        Layout.fillWidth: true
                        visible: internalName !== "cloud"
                        checked: modelData.split('|')[2] === 'enabled'
                        text: displayName
                        leftPadding: 6
                        rightPadding: 6
                        topPadding: 8
                        bottomPadding: 8
                        background: Rectangle {
                            radius: 10
                            color: hovered ? Qt.rgba(page.emeraldAccent.r, page.emeraldAccent.g, page.emeraldAccent.b, 0.08) : "transparent"
                        }
                        onToggled: DaemonDbusInterface.setLinkProviderState(internalName, checked)
                    }
                }
            }
        }

        // Custom / Static IP Devices Card (LAN / WireGuard)
        Rectangle {
            Layout.fillWidth: true
            implicitHeight: customIpCol.implicitHeight + 28
            radius: 18
            color: page.cardBg
            border.width: 1
            border.color: page.borderSubtle

            DBusProperty {
                id: customDevicesProperty
                object: DaemonDbusInterface
                read: "customDevices"
                defaultValue: []
            }

            ColumnLayout {
                id: customIpCol
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: 14
                }
                spacing: 8

                QQC2.Label {
                    text: i18n("STATIC IP DEVICES (LAN / WIREGUARD)")
                    font.pixelSize: 10
                    font.bold: true
                    font.letterSpacing: 0.9
                    opacity: 0.6
                }

                RowLayout {
                    Layout.fillWidth: true
                    spacing: 8

                    QQC2.TextField {
                        id: customIpField
                        Layout.fillWidth: true
                        placeholderText: i18n("Add IP (e.g. 192.168.1.50 or 10.8.0.3)")
                        font.pixelSize: 12
                        leftPadding: 12
                        rightPadding: 12
                        topPadding: 7
                        bottomPadding: 7
                        onAccepted: addCustomIpBtn.clicked()

                        background: Rectangle {
                            radius: 11
                            color: page.isDark ? "#1C1C1F" : "#FFFFFF"
                            border.width: customIpField.activeFocus ? 1.5 : 1
                            border.color: customIpField.activeFocus ? page.emeraldAccent : page.borderSubtle
                        }
                    }

                    QQC2.Button {
                        id: addCustomIpBtn
                        text: i18n("Add")
                        implicitHeight: 34
                        implicitWidth: 64
                        enabled: customIpField.text.trim().length > 0
                        onClicked: {
                            const ip = customIpField.text.trim();
                            if (ip.length === 0) return;
                            const list = (customDevicesProperty.value || []).slice();
                            if (list.indexOf(ip) === -1) {
                                list.push(ip);
                                DaemonDbusInterface.setCustomDevices(list);
                            }
                            customIpField.text = "";
                        }
                        background: Rectangle {
                            radius: 11
                            color: addCustomIpBtn.enabled ? page.emeraldAccent : (page.isDark ? "#2D2D31" : "#D9D3C5")
                        }
                        contentItem: QQC2.Label {
                            text: addCustomIpBtn.text
                            color: "#FFFFFF"
                            font.pixelSize: 12
                            font.bold: true
                            horizontalAlignment: Text.AlignHCenter
                            verticalAlignment: Text.AlignVCenter
                        }
                    }
                }

                Repeater {
                    model: customDevicesProperty.value

                    Rectangle {
                        required property string modelData
                        Layout.fillWidth: true
                        implicitHeight: 34
                        radius: 10
                        color: page.isDark ? "#1C1C1F" : "#FFFFFF"
                        border.width: 1
                        border.color: page.borderSubtle

                        RowLayout {
                            anchors.fill: parent
                            anchors.leftMargin: 12
                            anchors.rightMargin: 8

                            QQC2.Label {
                                Layout.fillWidth: true
                                text: modelData
                                font.pixelSize: 12
                                elide: Text.ElideRight
                            }

                            QQC2.ToolButton {
                                text: "×"
                                implicitWidth: 26
                                implicitHeight: 26
                                onClicked: {
                                    const list = (customDevicesProperty.value || []).filter(item => item !== modelData);
                                    DaemonDbusInterface.setCustomDevices(list);
                                }
                            }
                        }
                    }
                }
            }
        }

        // Updates & About Card
        Rectangle {
            Layout.fillWidth: true
            implicitHeight: aboutCol.implicitHeight + 16
            radius: 18
            color: page.cardBg
            border.width: 1
            border.color: page.borderSubtle

            ColumnLayout {
                id: aboutCol
                anchors {
                    left: parent.left
                    right: parent.right
                    top: parent.top
                    margins: 8
                }
                spacing: 2

                QQC2.ItemDelegate {
                    id: checkUpdatesBtn
                    property string updateStatus: i18n("Check GitHub Releases for a newer version")
                    property string releaseUrl: "https://github.com/SvishOps/Sync/releases/latest"
                    property bool checking: false
                    property bool checkedOnce: false

                    Layout.fillWidth: true
                    leftPadding: 10
                    rightPadding: 10
                    topPadding: 10
                    bottomPadding: 10

                    background: Rectangle {
                        radius: 12
                        color: checkUpdatesBtn.hovered
                               ? Qt.rgba(page.emeraldAccent.r, page.emeraldAccent.g, page.emeraldAccent.b, 0.10)
                               : "transparent"
                    }

                    contentItem: RowLayout {
                        spacing: 12
                        Kirigami.Icon {
                            source: "qrc:/icons/kdeconnect/ui/refresh.svg"
                            isMask: true
                            color: page.emeraldAccent
                            implicitWidth: 18
                            implicitHeight: 18
                        }
                        ColumnLayout {
                            Layout.fillWidth: true
                            spacing: 1
                            QQC2.Label {
                                text: checkUpdatesBtn.checking ? i18n("Checking for Updates…") : i18n("Check for Updates")
                                font.pixelSize: 13
                                font.bold: true
                            }
                            QQC2.Label {
                                Layout.fillWidth: true
                                text: checkUpdatesBtn.updateStatus
                                font.pixelSize: 11
                                opacity: 0.68
                                elide: Text.ElideRight
                            }
                        }
                    }

                    onClicked: {
                        if (checking) return;
                        if (checkedOnce) {
                            Qt.openUrlExternally(releaseUrl);
                            return;
                        }
                        checking = true;
                        updateStatus = i18n("Contacting GitHub Releases…");
                        const xhr = new XMLHttpRequest();
                        xhr.open("GET", "https://api.github.com/repos/SvishOps/Sync/releases/latest");
                        xhr.setRequestHeader("Accept", "application/vnd.github+json");
                        xhr.onreadystatechange = function() {
                            if (xhr.readyState !== XMLHttpRequest.DONE) return;
                            checking = false;
                            checkedOnce = true;
                            if (xhr.status === 200) {
                                try {
                                    const data = JSON.parse(xhr.responseText);
                                    const tag = data.tag_name || "";
                                    if (data.html_url) releaseUrl = data.html_url;
                                    updateStatus = tag.length > 0
                                        ? i18n("Latest release: %1 — Click again to open download page", tag)
                                        : i18n("Click again to open Sync Releases");
                                } catch (e) {
                                    updateStatus = i18n("Could not parse release info — click again to open Releases");
                                }
                            } else {
                                updateStatus = i18n("Unable to check right now — click again to open Releases");
                            }
                        };
                        xhr.send();
                    }
                }

                Rectangle {
                    Layout.fillWidth: true
                    Layout.leftMargin: 10
                    Layout.rightMargin: 10
                    height: 1
                    color: page.borderSubtle
                }

                QQC2.ItemDelegate {
                    id: aboutBtn
                    Layout.fillWidth: true
                    leftPadding: 10
                    rightPadding: 10
                    topPadding: 10
                    bottomPadding: 10

                    background: Rectangle {
                        radius: 12
                        color: aboutBtn.hovered
                               ? Qt.rgba(page.emeraldAccent.r, page.emeraldAccent.g, page.emeraldAccent.b, 0.10)
                               : "transparent"
                    }

                    contentItem: RowLayout {
                        spacing: 12
                        Image {
                            source: "qrc:/icons/kdeconnect/kdeconnect.svg"
                            sourceSize.width: 20
                            sourceSize.height: 20
                            width: 20
                            height: 20
                            fillMode: Image.PreserveAspectFit
                        }
                        QQC2.Label {
                            Layout.fillWidth: true
                            text: i18n("About Sync")
                            font.pixelSize: 13
                            font.bold: true
                        }
                    }

                    onClicked: applicationWindow().pageStack.layers.push(Qt.createComponent("org.kde.kirigamiaddons.formcard", "AboutPage"))
                }
            }
        }
    }

    footer: Rectangle {
        height: 58
        color: page.cardBg

        Rectangle {
            anchors.top: parent.top
            anchors.left: parent.left
            anchors.right: parent.right
            height: 1
            color: page.borderSubtle
        }

        RowLayout {
            anchors.fill: parent
            anchors.leftMargin: 18
            anchors.rightMargin: 18
            Item { Layout.fillWidth: true }
            QQC2.Button {
                id: doneBtn
                text: i18n("Done")
                implicitWidth: 88
                implicitHeight: 34
                onClicked: {
                    DaemonDbusInterface.setAnnouncedName(deviceNameField.text);
                    page.Kirigami.PageStack.closeDialog();
                }
                background: Rectangle {
                    radius: 17
                    color: doneBtn.pressed ? "#237D5F" : page.emeraldAccent
                }
                contentItem: QQC2.Label {
                    text: doneBtn.text
                    color: "#FFFFFF"
                    font.pixelSize: 12
                    font.bold: true
                    horizontalAlignment: Text.AlignHCenter
                    verticalAlignment: Text.AlignVCenter
                }
            }
        }
    }
}
