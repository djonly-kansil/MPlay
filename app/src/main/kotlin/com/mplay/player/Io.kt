package com.mplay.player

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object Io {
    val executor: ExecutorService = Executors.newFixedThreadPool(2)
}
