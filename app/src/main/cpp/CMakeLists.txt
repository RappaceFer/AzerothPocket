cmake_minimum_required(VERSION 3.22.1)
project(droiddeck C CXX)

set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -Wno-unused-function -Wimplicit-function-declaration")

set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-z,max-page-size=16384")
set(CMAKE_EXE_LINKER_FLAGS "${CMAKE_EXE_LINKER_FLAGS} -Wl,-z,max-page-size=16384")

add_subdirectory(adrenotools)

add_subdirectory(thirdparty/dxbc)

# Pin ZeroFG to a fixed revision instead of vendoring thousands of generated shader lines.
include(FetchContent)
set(ZEROFG_VULKAN_HEADERS_DIR "${CMAKE_SYSROOT}/usr/include" CACHE PATH "" FORCE)
set(ZEROFG_PREBUILT_SHADERS ON CACHE STRING "" FORCE)
FetchContent_Declare(zerofg
    GIT_REPOSITORY https://github.com/hy300leosquizz-ctrl/ZeroFG.git
    GIT_TAG e6ca7ef9f9765db89847b6d8eed352e458f1a8bb
    GIT_PROGRESS TRUE
)
FetchContent_MakeAvailable(zerofg)

set(DDFG_UPSTREAM "v0.3.0")
set(DDFG_CHAIN_SRC
        framegen/ddfg/framegen.cpp
        framegen/ddfg/framegen.hpp
        framegen/ddfg/record_impl.inc
        framegen/ddfg/config.hpp
        framegen/ddfg/embedded_shaders.hpp
        framegen/ddfg/ddfg_engine.cpp
)
set(DDFG_HASH_INPUT "")
foreach(f ${DDFG_CHAIN_SRC})
    file(SHA256 "${CMAKE_CURRENT_SOURCE_DIR}/${f}" _h)
    string(APPEND DDFG_HASH_INPUT "${_h}")
endforeach()
string(SHA256 DDFG_CHAIN_HASH_FULL "${DDFG_HASH_INPUT}")
string(SUBSTRING "${DDFG_CHAIN_HASH_FULL}" 0 12 DDFG_CHAIN_HASH)
message(STATUS "dd-fg chain: win-fg ${DDFG_UPSTREAM} (src ${DDFG_CHAIN_HASH})")

add_subdirectory(waylandcomp)
add_library(sdnative SHARED sdnative/sdnative.c)
target_link_libraries(sdnative log)

add_library(deviceinfo SHARED deviceinfo/vkinfo.c)
target_link_libraries(deviceinfo dl)

add_library(gpuclock SHARED gpuclock/kgsl_clock.c gpuclock/kgsl_busy.c)

add_library(termux SHARED termux/termux.c)

# An executable packaged as a library: the only place a targetSdk 29+ app may execute files from.
add_library(ddexec SHARED ddexec/ddexec.c)
target_compile_options(ddexec PRIVATE -O2 -ffreestanding -fno-builtin -fno-stack-protector -fno-asynchronous-unwind-tables)
target_link_options(ddexec PRIVATE -nostdlib -Wl,-e,_start -Wl,-z,noexecstack -Wl,--no-undefined -Wl,-Bsymbolic
    -Wl,-z,max-page-size=16384)

add_library(ddvenc SHARED venc/venc_server.cpp)
target_compile_features(ddvenc PRIVATE cxx_std_17)
target_link_libraries(ddvenc mediandk log)

