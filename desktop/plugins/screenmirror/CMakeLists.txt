kdeconnect_add_plugin(kdeconnect_screenmirror SOURCES screenmirrorplugin.cpp)
target_link_libraries(kdeconnect_screenmirror
    kdeconnectcore
    Qt::DBus
    Qt::Gui
    Qt::Widgets
    KF6::I18n
)
