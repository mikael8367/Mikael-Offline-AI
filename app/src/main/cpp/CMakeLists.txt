cmake_minimum_required(VERSION 3.22.1)
project(mikael_llama_android LANGUAGES C CXX)

include(FetchContent)

# Static llama/ggml targets are linked into the JNI shared library.
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# Keep the native build CPU-only and portable across Android ARM64 devices.
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(GGML_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GGML_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

FetchContent_Declare(
    llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG b13504
    GIT_SHALLOW TRUE
)

FetchContent_MakeAvailable(llama_cpp)

add_library(mikael_llama SHARED llama_jni.cpp)
target_compile_features(mikael_llama PRIVATE cxx_std_17)
target_compile_options(mikael_llama PRIVATE -Wall -Wextra -Wno-unused-parameter)

find_library(android_log log REQUIRED)

target_link_libraries(
    mikael_llama
    PRIVATE
    llama
    ${android_log}
)
