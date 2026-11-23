# Copyright 2026 Google LLC.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# Windows preamble for fetch_content.cmake: forces static libs + /MD CRT and
# populates zlib before libpng/minizip call find_package(ZLIB).

include("${CMAKE_CURRENT_LIST_DIR}/litertlm_platform.cmake")

set(WITH_STATIC_CRT OFF CACHE BOOL "ANTLR: use /MD runtime" FORCE)
set(ANTLR_BUILD_SHARED OFF CACHE BOOL "ANTLR: static runtime only" FORCE)
set(KISSFFT_STATIC ON CACHE BOOL "KissFFT: build static library" FORCE)

# Use portable C in LibPNG on Windows ARM64 (avoids cl.exe NEON issues).
litertlm_windows_normalize_arch("${CMAKE_SYSTEM_PROCESSOR}" _litertlm_win_proc_arch)
litertlm_windows_normalize_arch("${CMAKE_CXX_COMPILER_ARCHITECTURE_ID}" _litertlm_win_cc_arch)
if(_litertlm_win_proc_arch STREQUAL "ARM64" OR _litertlm_win_cc_arch STREQUAL "ARM64")
  set(PNG_ARM_NEON "off" CACHE STRING "LibPNG: portable C on Windows ARM64" FORCE)
endif()

# Fetch zlib first so FindZLIB in libpng/minizip resolves to the bundled target.
set(LITERTLM_ZLIB_SRC_DIR ${LITERTLM_THIRD_PARTY_DIR}/zlib CACHE PATH "Path to zlib source directory")
set(LITERTLM_ZLIB_TAG "v1.3.2" CACHE STRING "ZLIB git tag")
FetchContent_Declare(
  zlib_lib
  GIT_REPOSITORY https://github.com/madler/zlib
  GIT_TAG ${LITERTLM_ZLIB_TAG}
  GIT_SHALLOW true
  SOURCE_DIR ${LITERTLM_ZLIB_SRC_DIR}
)
block()
  set(BUILD_SHARED_LIBS OFF)
  FetchContent_MakeAvailable(zlib_lib)
endblock()

set(LITERTLM_WINDOWS_ZLIB_TARGET "")
if(TARGET zlibstatic)
  set(LITERTLM_WINDOWS_ZLIB_TARGET zlibstatic)
elseif(TARGET zlib)
  set(LITERTLM_WINDOWS_ZLIB_TARGET zlib)
endif()

if(LITERTLM_WINDOWS_ZLIB_TARGET)
  FetchContent_GetProperties(zlib_lib
    SOURCE_DIR LITERTLM_WINDOWS_ZLIB_SOURCE_DIR
    BINARY_DIR LITERTLM_WINDOWS_ZLIB_BINARY_DIR)
  # FindZLIB overwrites ZLIB_INCLUDE_DIRS with ZLIB_INCLUDE_DIR, which would
  # drop BINARY_DIR (where zlib generates zconf.h). Stage both headers together
  # in a single include dir so FindZLIB and target includes always find zconf.h.
  set(LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR "${LITERTLM_WINDOWS_ZLIB_BINARY_DIR}/litertlm_include")
  file(MAKE_DIRECTORY "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}")
  file(COPY_FILE
    "${LITERTLM_WINDOWS_ZLIB_SOURCE_DIR}/zlib.h"
    "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}/zlib.h"
    ONLY_IF_DIFFERENT)
  if(EXISTS "${LITERTLM_WINDOWS_ZLIB_BINARY_DIR}/zconf.h")
    file(COPY_FILE
      "${LITERTLM_WINDOWS_ZLIB_BINARY_DIR}/zconf.h"
      "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}/zconf.h"
      ONLY_IF_DIFFERENT)
  elseif(EXISTS "${LITERTLM_WINDOWS_ZLIB_SOURCE_DIR}/zconf.h")
    file(COPY_FILE
      "${LITERTLM_WINDOWS_ZLIB_SOURCE_DIR}/zconf.h"
      "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}/zconf.h"
      ONLY_IF_DIFFERENT)
  endif()
  target_include_directories(${LITERTLM_WINDOWS_ZLIB_TARGET} PUBLIC
    "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}")
  if(NOT TARGET ZLIB::ZLIB)
    add_library(ZLIB::ZLIB ALIAS ${LITERTLM_WINDOWS_ZLIB_TARGET})
  endif()
  message(STATUS "[LiteRTLM] find_package(ZLIB) resolves to bundled '${LITERTLM_WINDOWS_ZLIB_TARGET}'")
else()
  message(WARNING "[LiteRTLM] zlib defined neither 'zlibstatic' nor 'zlib'; find_package(ZLIB) will fail.")
endif()

# Pre-seeds FindZLIB result variables in the caller's scope (macro for block()).
macro(litertlm_windows_zlib_hints)
  if(LITERTLM_WINDOWS_ZLIB_TARGET)
    set(ZLIB_LIBRARY ${LITERTLM_WINDOWS_ZLIB_TARGET})
    set(ZLIB_LIBRARIES ${LITERTLM_WINDOWS_ZLIB_TARGET})
    set(ZLIB_INCLUDE_DIR "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}")
    set(ZLIB_INCLUDE_DIRS "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}")
    set(ZLIB_ROOT "${LITERTLM_WINDOWS_ZLIB_INCLUDE_DIR}")
  endif()
endmacro()

litertlm_windows_zlib_hints()
