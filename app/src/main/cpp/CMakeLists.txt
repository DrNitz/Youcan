cmake_minimum_required(VERSION 3.10)

project(youcan_whisper)

set(CMAKE_CXX_STANDARD 17)
set(WHISPER_DIR ${CMAKE_CURRENT_SOURCE_DIR}/whisper_cpp)

# Build ggml as static libraries linked directly into libwhisper.so
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_CCACHE OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)

add_subdirectory(${WHISPER_DIR}/ggml ggml_build)

# Always optimize ggml & whisper even in Android Debug builds so inference stays fast.
foreach(tgt IN ITEMS ggml ggml-base ggml-cpu)
    if(TARGET ${tgt})
        target_compile_options(${tgt} PRIVATE -O3)
    endif()
endforeach()

add_library(
    whisper
    SHARED
    ${WHISPER_DIR}/src/whisper.cpp
    ${WHISPER_DIR}/src/aneforge/whisper-aneforge.cpp
    ${CMAKE_CURRENT_SOURCE_DIR}/whisper_jni.c
)

target_include_directories(
    whisper
    PRIVATE
    ${WHISPER_DIR}
    ${WHISPER_DIR}/src
    ${WHISPER_DIR}/include
    ${WHISPER_DIR}/ggml/include
    ${WHISPER_DIR}/ggml/src
    ${WHISPER_DIR}/ggml/src/ggml-cpu
)

target_compile_definitions(
    whisper
    PRIVATE
    GGML_USE_CPU
    WHISPER_VERSION="1.9.6"
)

target_compile_options(
    whisper
    PRIVATE
    -O3
    -ffunction-sections
    -fdata-sections
)

target_link_options(
    whisper
    PRIVATE
    -Wl,--gc-sections
    -Wl,-z,max-page-size=16384
)

find_library(LOG_LIB log)
target_link_libraries(whisper PRIVATE ${LOG_LIB} android ggml)
