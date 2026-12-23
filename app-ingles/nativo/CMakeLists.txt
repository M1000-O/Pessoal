# Compila a ponte junto com o motor. Use o compilar.sh, que passa os ajustes certos.
cmake_minimum_required(VERSION 3.22)
project(ingles CXX C)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

add_subdirectory(${BERGAMOT} bergamot EXCLUDE_FROM_ALL)

# Esta parte do motor usa instruções da Intel sem incluir o cabeçalho delas.
if(ANDROID_ABI STREQUAL "x86_64")
  target_compile_options(faiss PRIVATE -include immintrin.h)
endif()

add_library(ingles SHARED ponte.cpp)
target_link_libraries(ingles PRIVATE bergamot-translator)
if(NOT ANDROID)
  find_package(JNI REQUIRED)
  target_include_directories(ingles PRIVATE ${JNI_INCLUDE_DIRS})
endif()
# Só as funções da ponte ficam visíveis; o resto é cortado do arquivo final.
target_link_options(ingles PRIVATE -Wl,--exclude-libs,ALL -Wl,--gc-sections -s)
