package com.herosheet.pipeline

import java.io.File
import kotlin.system.exitProcess

private const val USAGE =
    "Usage: content-pipeline --source <5e-database/src/2024/en> --out <dir> [--report <report.md>]"

fun main(args: Array<String>) {
    val options = args.toList().chunked(2).associate { it[0] to it.getOrNull(1) }
    val source = options["--source"]?.let(::File)
    val out = options["--out"]?.let(::File)
    if (source == null || out == null) {
        System.err.println(USAGE)
        exitProcess(2)
    }
    val pipeline = Pipeline(source, out)
    val pack = pipeline.run()
    val reportFile = File(options["--report"] ?: "report.md")
    reportFile.writeText(ReportWriter.render(pack, pipeline.report))
    println("Wrote ${pack.files.size} files for ${pack.id} ${pack.version}; report: $reportFile")
}
