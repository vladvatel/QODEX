# QODEX Native JNI Bridge (NDK / CMake)
# [TODO-ANDROID-STUDIO] Uncomment externalNativeBuild in app/build.gradle.kts
# after installing Android NDK & CMake 3.22.1+ via SDK Manager.

cmake_minimum_required(VERSION 3.22.1)
project("qodex_native_bridge" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    qodex_native_bridge
    SHARED
    qodex_native_bridge.cpp
)

find_library(
    log-lib
    log
)

target_link_libraries(
    qodex_native_bridge
    ${log-lib}
)

# [TODO-ANDROID-STUDIO] Link prebuilt offline runtimes here when adding native ARM64 binaries:
# add_library(qodex_python3 SHARED IMPORTED)
# set_target_properties(qodex_python3 PROPERTIES IMPORTED_LOCATION
#     ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libqodex_python3.so)
#
# add_library(qodex_php8 SHARED IMPORTED)
# set_target_properties(qodex_php8 PROPERTIES IMPORTED_LOCATION
#     ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libqodex_php8.so)
