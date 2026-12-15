// SPDX-FileCopyrightText: 2022 Carl Schwan <carl@carlschwan.eu>
// SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL

import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import org.kde.kirigami as Kirigami
import org.kde.kirigamiaddons.formcard as FormCard
import org.kde.kdeconnect
import org.kde.kdeconnect.app

Kirigami.ScrollablePage
{
    id: page
    title: i18nc("@title:window", "Settings")

    ColumnLayout
    {

        FormCard.FormCard {
            Layout.topMargin: Kirigami.Units.gridUnit

            FormCard.FormTextFieldDelegate {
                id: deviceNameField
                text: announcedNameProperty.value
                onAccepted: DaemonDbusInterface.setAnnouncedName(text);
                label: i18n("Device name")

                DBusProperty {
                    id: announcedNameProperty
                    object: DaemonDbusInterface
                    read: "announcedName"
                    defaultValue: ""
                }
            }
        }

        FormCard.FormHeader {
            title: i18nc("@title:group", "Backends")
        }

        FormCard.FormCard {
            DBusProperty {
                id: linkProvidersProperty
                object: DaemonDbusInterface
                read: "linkProviders"
                defaultValue: []
            }
            visible: linkProvidersProperty.value.length > 0

            Repeater {
                model: linkProvidersProperty.value

                FormCard.FormCheckDelegate {
                    required property string modelData

                    readonly property string displayName: modelData.split('|')[0]
                    readonly property string internalName: modelData.split('|')[1]

                    checked: modelData.split('|')[2] === 'enabled'
                    text: displayName

                    onToggled: DaemonDbusInterface.setLinkProviderState(internalName, checked);
                }
            }
        }

        FormCard.FormHeader {
            title: i18nc("@title:group", "Sync Cloud (OCI / NetBird)")
        }

        FormCard.FormCard {
            FormCard.FormTextFieldDelegate {
                id: cloudUrlField
                label: i18n("Server URL (e.g. ws://100.x.x.x:8716)")
                text: cloudUrlProp.value
                onAccepted: DaemonDbusInterface.setCloudServerUrl(text)

                DBusProperty {
                    id: cloudUrlProp
                    object: DaemonDbusInterface
                    read: "cloudServerUrl"
                    defaultValue: ""
                }
            }

            FormCard.FormDelegateSeparator {}

            FormCard.FormTextFieldDelegate {
                id: cloudTokenField
                label: i18n("Room Token")
                echoMode: TextInput.Password
                text: cloudTokenProp.value
                onAccepted: DaemonDbusInterface.setCloudRoomToken(text)

                DBusProperty {
                    id: cloudTokenProp
                    object: DaemonDbusInterface
                    read: "cloudRoomToken"
                    defaultValue: ""
                }
            }

            FormCard.FormDelegateSeparator {}

            FormCard.FormButtonDelegate {
                text: i18n("Save & Connect Cloud")
                icon.name: 'network-connect'
                onClicked: {
                    DaemonDbusInterface.setCloudServerUrl(cloudUrlField.text)
                    DaemonDbusInterface.setCloudRoomToken(cloudTokenField.text)
                    DaemonDbusInterface.setLinkProviderState("cloud", true)
                }
            }
        }

        FormCard.FormCard {
            Layout.topMargin: Kirigami.Units.gridUnit

            FormCard.FormButtonDelegate {
                id: checkUpdatesBtn
                property string updateStatus: i18n("Check GitHub Releases for a newer version")
                property string releaseUrl: "https://github.com/SvishOps/Sync/releases/latest"
                property bool checking: false
                property bool checkedOnce: false

                text: checking ? i18n("Checking for Updates…") : i18n("Check for Updates")
                description: updateStatus
                icon.name: 'download'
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
                                    ? i18n("Latest release: %1 — Click to open download page", tag)
                                    : i18n("Click to open Sync Releases");
                                Qt.openUrlExternally(releaseUrl);
                            } catch (e) {
                                updateStatus = i18n("Could not parse release info — click to open Releases");
                                Qt.openUrlExternally(releaseUrl);
                            }
                        } else {
                            updateStatus = i18n("Unable to check right now — click to open Releases");
                            Qt.openUrlExternally(releaseUrl);
                        }
                    };
                    xhr.send();
                }
            }

            FormCard.FormDelegateSeparator {}

            FormCard.FormButtonDelegate {
                text: i18n("About Sync")
                onClicked: applicationWindow().pageStack.layers.push(Qt.createComponent("org.kde.kirigamiaddons.formcard", "AboutPage"))
                icon.name: 'kdeconnect'
            }

            FormCard.FormDelegateSeparator {}

            FormCard.FormButtonDelegate {
                text: i18n("About KDE")
                onClicked: applicationWindow().pageStack.layers.push(Qt.createComponent("org.kde.kirigamiaddons.formcard", "AboutKDEPage"))
                icon.name: 'kde'
            }
        }
    }

    footer: ToolBar {
        contentItem: RowLayout {
            Item { Layout.fillWidth: true }
            Button {
                text: i18n("Close")
                display: AbstractButton.TextOnly
                onClicked: {
                    DaemonDbusInterface.setAnnouncedName(deviceNameField.text);
                    page.Kirigami.PageStack.closeDialog();
                }
            }
        }
    }
}
