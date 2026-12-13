cmake_minimum_required(VERSION 3.22.1)

project(rawbridge LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_C_STANDARD 11)

set(LIBRAW_DIR ${CMAKE_CURRENT_SOURCE_DIR}/libraw)

# 官方 CMake 脚本在 Android 上要探测 jpeg/lcms/zlib，这里直接抓源码自己编：
# 只解 RAW 出 RGB，不需要 JPEG(缩略图)/LCMS(色彩配置)/Jasper。
file(GLOB_RECURSE LIBRAW_SOURCES CONFIGURE_DEPENDS ${LIBRAW_DIR}/src/*.cpp)
list(FILTER LIBRAW_SOURCES EXCLUDE REGEX "/integration/")

add_library(libraw STATIC ${LIBRAW_SOURCES})
target_include_directories(libraw PUBLIC ${LIBRAW_DIR} ${LIBRAW_DIR}/libraw)
target_compile_definitions(libraw PUBLIC LIBRAW_NODLL=1)
target_compile_options(libraw PRIVATE -O3 -fvisibility=hidden -ffunction-sections -fdata-sections)

add_library(rawbridge SHARED raw_jni.cpp)
target_link_libraries(rawbridge libraw android log jnigraphics)
target_compile_options(rawbridge PRIVATE -O2 -fvisibility=hidden)