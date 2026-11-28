cmake_minimum_required(VERSION 3.18)
project(lens24_native_safety CXX)

set(LENS24_CPP_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../main/cpp")
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

option(LENS24_SANITIZE "Comma-separated sanitizers: address,undefined" "")

if(LENS24_SANITIZE)
  string(REPLACE "," ";" SAN_LIST "${LENS24_SANITIZE}")
  foreach(SAN IN LISTS SAN_LIST)
    string(APPEND SAN_FLAGS " -fsanitize=${SAN}")
  endforeach()
  string(APPEND CMAKE_CXX_FLAGS "${SAN_FLAGS}")
  string(APPEND CMAKE_EXE_LINKER_FLAGS "${SAN_FLAGS}")
endif()

add_subdirectory("${LENS24_CPP_ROOT}/libyuv" libyuv_build)

add_library(frame_ingest STATIC
  "${LENS24_CPP_ROOT}/crossplatform/jniImpl/FrameIngest.cpp")
target_include_directories(frame_ingest PUBLIC
  "${LENS24_CPP_ROOT}/crossplatform/jniImpl")
target_link_libraries(frame_ingest PUBLIC libyuv)

add_executable(frame_ingest_smoke frame_ingest_smoke.cpp)
target_link_libraries(frame_ingest_smoke PRIVATE frame_ingest)

include(CheckCXXCompilerFlag)
check_cxx_compiler_flag("-fsanitize=fuzzer" COMPILER_HAS_FUZZER)
if(COMPILER_HAS_FUZZER)
  add_executable(fuzz_frame_ingest fuzz_frame_ingest.cpp)
  target_link_libraries(fuzz_frame_ingest PRIVATE frame_ingest)
  target_compile_options(fuzz_frame_ingest PRIVATE -fsanitize=fuzzer)
  target_link_options(fuzz_frame_ingest PRIVATE -fsanitize=fuzzer)
endif()
