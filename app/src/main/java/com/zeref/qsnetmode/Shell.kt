package com.zeref.qsnetmode

import java.io.BufferedReader
import java.io.InputStreamReader

object Shell {
    data class Result(val code: Int, val out: String, val err: String)
    fun su(cmd: String): Result {
        val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val out = BufferedReader(InputStreamReader(proc.inputStream)).readText()
        val err = BufferedReader(InputStreamReader(proc.errorStream)).readText()
        val code = proc.waitFor()
        return Result(code, out.trim(), err.trim())
    }
}
