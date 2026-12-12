cmake_minimum_required(VERSION 3.16)
project(swerve_native LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

option(SWV_FETCH_DEPENDENCIES "Fetch zlib/libpng when system packages are unavailable" ON)
option(JBED_FETCH_LIBPNG "Fetch the pinned libpng source instead of using an installed library" ${SWV_FETCH_DEPENDENCIES})

include(FetchContent)
set(swv_download_timestamp_args)
if(POLICY CMP0135)
    cmake_policy(SET CMP0135 NEW)
    set(swv_download_timestamp_args DOWNLOAD_EXTRACT_TIMESTAMP TRUE)
endif()

find_package(ZLIB QUIET)
if(NOT ZLIB_FOUND)
    if(NOT SWV_FETCH_DEPENDENCIES)
        message(FATAL_ERROR "zlib was not found. Install zlib or configure with -DSWV_FETCH_DEPENDENCIES=ON.")
    endif()
    set(ZLIB_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(ZLIB_BUILD_TESTING OFF CACHE BOOL "" FORCE)
    set(ZLIB_BUILD_SHARED OFF CACHE BOOL "" FORCE)
    set(ZLIB_BUILD_STATIC ON CACHE BOOL "" FORCE)
    set(ZLIB_INSTALL OFF CACHE BOOL "" FORCE)
    FetchContent_Declare(swv_zlib
        URL https://github.com/madler/zlib/archive/refs/tags/v1.3.1.tar.gz
        ${swv_download_timestamp_args})
    FetchContent_MakeAvailable(swv_zlib)
    # Swerve links the static target; zlib's always-created shared target adds
    # a Windows resource-compiler dependency we do not need in this build.
    if(TARGET zlib)
        set_target_properties(zlib PROPERTIES EXCLUDE_FROM_ALL TRUE)
    endif()
    if(TARGET zlibstatic)
        set_target_properties(zlibstatic PROPERTIES POSITION_INDEPENDENT_CODE ON)
        if(NOT TARGET ZLIB::ZLIB)
            add_library(ZLIB::ZLIB ALIAS zlibstatic)
        endif()
        # These are normal variables, not cache entries: caching a target name
        # would make a later configure think zlib came from the system and skip
        # adding the fetched zlib target to the build graph.
        # libpng's configure-time probe is run from its subdirectory and only
        # receives FindZLIB's singular include directory. Put both zlib.h and
        # the generated zconf.h in one stable include directory for that probe.
        configure_file("${swv_zlib_SOURCE_DIR}/zlib.h"
                       "${swv_zlib_BINARY_DIR}/zlib.h" COPYONLY)
        set(ZLIB_INCLUDE_DIR "${swv_zlib_BINARY_DIR}")
        set(ZLIB_LIBRARY zlibstatic)
        set(ZLIB_LIBRARIES zlibstatic)
        set(ZLIB_FOUND TRUE)
    else()
        message(FATAL_ERROR "The fetched zlib source did not define the zlibstatic target.")
    endif()
endif()

find_package(PNG QUIET)
if(NOT TARGET PNG::PNG)
    if(JBED_FETCH_LIBPNG)
        function(jbed_build_libpng)
            set(PNG_SHARED OFF)
            set(PNG_STATIC ON)
            set(PNG_FRAMEWORK OFF)
            set(PNG_TESTS OFF)
            set(PNG_TOOLS OFF)
            set(SKIP_INSTALL_ALL ON)
            FetchContent_Declare(swv_libpng
                URL https://github.com/pnggroup/libpng/archive/cd952f49f95bb27154ae77dbb103032d95f6e580.tar.gz
                URL_HASH SHA256=ef1bccad2b2a58eb3c09e06ffe3b72b8604abda8b5011e4c4bb5391989040f26
                ${swv_download_timestamp_args})
            FetchContent_MakeAvailable(swv_libpng)
            if(TARGET png_static)
                set_target_properties(png_static PROPERTIES POSITION_INDEPENDENT_CODE ON)
                add_library(PNG::PNG ALIAS png_static)
            elseif(TARGET png)
                set_target_properties(png PROPERTIES POSITION_INDEPENDENT_CODE ON)
                add_library(PNG::PNG ALIAS png)
            else()
                message(FATAL_ERROR "The fetched libpng source did not define a static PNG target.")
            endif()
        endfunction()
        jbed_build_libpng()
    else()
        find_package(PNG REQUIRED)
    endif()
endif()

set(kni_dir java/midp/src/share/native)
file(GLOB swerve_sources CONFIGURE_DEPENDS
    "*.c" "*.cpp"
    "rawapi/standard/*.cpp" "sys/*.cpp" "shared/*.c"
    "${kni_dir}/*.c" "${kni_dir}/standard/*.c")

add_library(jbedswerve STATIC ${swerve_sources})
target_compile_features(jbedswerve PUBLIC c_std_11 cxx_std_20)
target_include_directories(jbedswerve PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}" shared
    PRIVATE "${kni_dir}" "${CMAKE_CURRENT_SOURCE_DIR}/..")
target_link_libraries(jbedswerve PUBLIC ZLIB::ZLIB PNG::PNG)
if(CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(jbedswerve PUBLIC -fwrapv -ffp-contract=off)
endif()
if(CMAKE_CXX_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(jbedswerve PRIVATE $<$<COMPILE_LANGUAGE:CXX>:-fno-exceptions>)
endif()
if(UNIX AND NOT APPLE)
    target_link_libraries(jbedswerve PUBLIC m)
endif()

find_package(JNI QUIET)
if(JNI_FOUND)
    set(swv_jni_include_dirs ${JNI_INCLUDE_DIRS})
else()
    if(WIN32)
        set(swv_jni_platform_include "${CMAKE_CURRENT_SOURCE_DIR}/../jni/include/win32")
    else()
        set(swv_jni_platform_include "${CMAKE_CURRENT_SOURCE_DIR}/../jni/include/unix")
    endif()
    set(swv_jni_include_dirs
        "${CMAKE_CURRENT_SOURCE_DIR}/../jni/include"
        "${swv_jni_platform_include}")
endif()

find_package(Threads REQUIRED)
add_library(jsr184client SHARED
    "${CMAKE_CURRENT_SOURCE_DIR}/../jni/jni_runtime.cpp"
    "${CMAKE_CURRENT_SOURCE_DIR}/../jni/jni_bridge.cpp")
target_include_directories(jsr184client PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/../jni"
    "${CMAKE_CURRENT_SOURCE_DIR}/.."
    ${swv_jni_include_dirs})
target_compile_features(jsr184client PRIVATE cxx_std_20)
target_link_libraries(jsr184client PRIVATE jbedswerve Threads::Threads)
if(UNIX AND NOT APPLE AND CMAKE_CXX_COMPILER_ID MATCHES "GNU|Clang")
    target_link_options(jsr184client PRIVATE -Wl,--no-undefined)
endif()
if(CMAKE_SYSTEM_NAME STREQUAL "Linux"
   AND CMAKE_SYSTEM_PROCESSOR MATCHES "^(x86_64|amd64|AMD64)$"
   AND CMAKE_C_COMPILER_ID MATCHES "GNU|Clang")
    include(CheckCSourceCompiles)
    check_c_source_compiles("#include <features.h>\n#if !defined(__GLIBC__) || !defined(__x86_64__)\n#error not glibc x86_64\n#endif\nint main(void) { return 0; }" SWV_GLIBC_X86_64)
    if(SWV_GLIBC_X86_64)
        # libpng calls double pow for gamma correction. Pin the old glibc
        # symbol version so binaries still run on the documented glibc 2.17 baseline.
        target_sources(jsr184client PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/../jni/glibc_pow_compat.c")
        target_link_options(jsr184client PRIVATE -Wl,--wrap=pow)
    endif()
endif()
target_compile_definitions(jsr184client PRIVATE SWV_BUILD_JNI=1)
if(CMAKE_CXX_COMPILER_ID MATCHES "GNU|Clang")
    target_compile_options(jsr184client PRIVATE -fno-exceptions -ffp-contract=off)
endif()
set_target_properties(jsr184client PROPERTIES OUTPUT_NAME "jsr184client")
if(WIN32)
    set_target_properties(jsr184client PROPERTIES PREFIX "" SUFFIX ".dll")
endif()

install(TARGETS jsr184client
    RUNTIME DESTINATION .
    LIBRARY DESTINATION .)
