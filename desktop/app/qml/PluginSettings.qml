/*
 * SPDX-FileCopyrightText: 2019 Nicolas Fella <nicolas.fella@gmx.de>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import org.kde.kirigami as Kirigami
import org.kde.kitemmodels as KItemModels
import org.kde.kdeconnect

Kirigami.ScrollablePage {
    id: root

    property string device
    property string filterString
    readonly property bool isPluginSettingsPage: true

    readonly property bool isDark: Kirigami.Theme.backgroundColor.r < 0.5
    readonly property color pageBg: isDark ? "#161618" : "#ECE7DD"
    readonly property color cardBg: isDark ? "#242427" : "#F7F4EC"
    readonly property color borderSubtle: isDark ? Qt.rgba(1, 1, 1, 0.10) : Qt.rgba(0, 0, 0, 0.08)
    readonly property color emeraldAccent: isDark ? "#3EC499" : "#2E9B77"

    title: i18n("Plugin Settings")

    background: Rectangle {
        color: root.pageBg
    }

    function openConfiguration(pluginName) {
        let source = pluginModel.pluginSource(pluginName);
        return pageStack.push(source, {
            title: pluginModel.pluginDisplayName(pluginName),
            device: root.device,
        });
    }

    header: Control {
        topPadding: Kirigami.Units.smallSpacing
        bottomPadding: Kirigami.Units.smallSpacing
        leftPadding: Kirigami.Units.smallSpacing
        rightPadding: Kirigami.Units.smallSpacing

        background: Rectangle {
            color: root.pageBg

            Kirigami.Separator {
                anchors {
                    left: parent.left
                    bottom: parent.bottom
                    right: parent.right
                }
                color: root.borderSubtle
            }
        }

        contentItem: Kirigami.SearchField {
            id: searchField
            onTextChanged: root.filterString = text;
            autoAccept: false
            focus: true
            Keys.onDownPressed: event => {
                pluginList.currentIndex = 0;
                event.accepted = false; // Pass to KeyNavigation.down
            }
            KeyNavigation.down: pluginList
        }
    }

    ListView {
        id: pluginList
        Accessible.role: Accessible.List
        model: KItemModels.KSortFilterProxyModel {
            filterString: root.filterString
            filterRoleName: "name"
            filterCaseSensitivity: Qt.CaseInsensitive

            sourceModel: PluginModel {
                id: pluginModel
                deviceId: device
            }
        }

        delegate: ItemDelegate {
            id: pluginDelegate

            width: ListView.view.width

            required property var model

            checkable: true
            checked: model.isChecked

            KeyNavigation.tab: settingsButton
            KeyNavigation.right: settingsButton

            Accessible.description: model.description
            Accessible.role: Accessible.CheckBox

            onToggled: {
                pluginList.currentIndex = model.index
                model.isChecked = !model.isChecked
            }

            contentItem: RowLayout {
                CheckBox {
                    id: serviceCheck
                    Layout.alignment: Qt.AlignVCenter
                    checked: pluginDelegate.model.isChecked

                    activeFocusOnTab: false
                    onToggled: {
                        pluginDelegate.model.isChecked = checked
                    }

                    Accessible.ignored: true
                }

                Kirigami.Icon {
                    source: pluginDelegate.model.iconName
                }

                ColumnLayout {
                    spacing: 0
                    Layout.fillWidth: true
                    Layout.alignment: Qt.AlignVCenter

                    Label {
                        Layout.fillWidth: true
                        text: pluginDelegate.model.name
                        elide: Text.ElideRight
                    }

                    Label {
                        Layout.fillWidth: true
                        text: pluginDelegate.model.description
                        elide: Text.ElideRight
                        font: Kirigami.Theme.smallFont
                        opacity: 0.7
                    }
                }

                ToolButton {
                    id: settingsButton

                    visible: pluginDelegate.model.configSource != ""

                    icon.name: "settings-configure"

                    onClicked: {
                        pageStack.push(pluginDelegate.model.configSource, {
                            title: pluginDelegate.model.name,
                            device: root.device,
                        });
                    }
                }
            }
        }
    }
}
