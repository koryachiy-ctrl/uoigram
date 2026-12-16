cmake_minimum_required(VERSION 3.22.1)
project("uoigram_native")

add_library(
    uoigram_native
    SHARED
    uoigram_native.cpp
)

find_library(log-lib log)
find_library(jnigraphics-lib jnigraphics)

target_link_libraries(
    uoigram_native
    ${log-lib}
    ${jnigraphics-lib}
)
