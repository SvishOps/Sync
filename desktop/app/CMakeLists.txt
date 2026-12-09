qt_add_resources(kdeconnect_custom_icons_SRCS ${CMAKE_SOURCE_DIR}/icons/custom_icons.qrc)

ecm_setup_version(${PROJECT_VERSION}
    VARIABLE_PREFIX KDECONNECT
    VERSION_HEADER ${CMAKE_CURRENT_BINARY_DIR}/kdeconnect-version.h
)

if (WIN32)
    include(ECMAddAppIcon)
    ecm_add_app_icon(kdeconnect_SRCS ICONS
        ${CMAKE_SOURCE_DIR}/icons/app/sc-apps-kdeconnect.svg
        ${CMAKE_SOURCE_DIR}/icons/windows/32-apps-kdeconnect.png
        ${CMAKE_SOURCE_DIR}/icons/windows/48-apps-kdeconnect.png
        ${CMAKE_SOURCE_DIR}/icons/windows/64-apps-kdeconnect.png
        ${CMAKE_SOURCE_DIR}/icons/windows/128-apps-kdeconnect.png
        ${CMAKE_SOURCE_DIR}/icons/windows/256-apps-kdeconnect.png
        ${CMAKE_SOURCE_DIR}/icons/windows/512-apps-kdeconnect.png
    )
endif()

add_executable(kdeconnect-app
    main.cpp
    qrcodegen.cpp
    qrcodegen.hpp
    qrcodeimageprovider.cpp
    qrcodeimageprovider.h
    ${kdeconnect_SRCS}
    ${kdeconnect_custom_icons_SRCS}
)

if (NOT MSVC)
    set_source_files_properties(qrcodegen.cpp qrcodeimageprovider.cpp PROPERTIES COMPILE_OPTIONS "-fexceptions")
endif()

set_target_properties(kdeconnect-app PROPERTIES OUTPUT_NAME "sync-app")

if (APPLE)
    target_sources(kdeconnect-app PRIVATE macosforegroundapp.mm)
endif()

ecm_add_qml_module(kdeconnect-app URI org.kde.kdeconnect.app)

ecm_target_qml_sources(kdeconnect-app SOURCES
    qml/Main.qml
    qml/mpris.qml
    qml/mousepad.qml
    qml/presentationRemote.qml
    qml/PluginItem.qml
    qml/BatteryInfo.qml
    qml/ConnectivityInfo.qml
    qml/DevicePage.qml
    qml/runcommand.qml
    qml/volume.qml
    qml/MprisSlider.qml
    qml/PluginSettings.qml
    qml/Settings.qml
    qml/WelcomePage.qml
    qml/NotificationPanel.qml
)

target_link_libraries(kdeconnect-app PRIVATE
    kdeconnectcore
    Qt::Quick
    Qt::QuickControls2
    Qt::Widgets
    Qt::Network
    KF6::CoreAddons
    KF6::I18n
    KF6::I18nQml
    KF6::ColorScheme
    KF6::Crash
    KF6::ItemModels
    KF6::DBusAddons
    KF6::WindowSystem
)

if (BLUETOOTH_ENABLED)
    find_package(Qt6 ${QT_MIN_VERSION} QUIET COMPONENTS Bluetooth)
    if (Qt6Bluetooth_FOUND)
        target_compile_definitions(kdeconnect-app PRIVATE -DSYNC_QT_BLUETOOTH)
        target_link_libraries(kdeconnect-app PRIVATE Qt6::Bluetooth)
    endif()
endif()

if (APPLE)
    target_link_libraries(kdeconnect-app PRIVATE "-framework AppKit")
endif()

set_target_properties(kdeconnect-app PROPERTIES MACOSX_BUNDLE FALSE)
install(TARGETS kdeconnect-app ${KDECONNECT_INSTALL_TARGETS_DEFAULT_ARGS_BUNDLE})
install(PROGRAMS org.kde.kdeconnect.app.desktop DESTINATION ${KDE_INSTALL_APPDIR})
if (WIN32)
    install(FILES ${CMAKE_SOURCE_DIR}/scripts/configure-windows-firewall.ps1 DESTINATION ${KDE_INSTALL_BINDIR})
endif()
