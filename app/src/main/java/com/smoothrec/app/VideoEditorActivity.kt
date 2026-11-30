package com.smoothrec.app

import android.app.Activity
import android.os.Bundle
import android.net.Uri
import android.view.View
import android.widget.*
import android.widget.MediaController
import android.os.Handler
import android.os.Looper
import android.media.MediaMetadataRetriever
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.os.Build
import android.graphics.Color
import androidx.media3.common.MediaItem
import androidx.media3.transformer.*
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.Executors

@OptIn(androidx.media3.common.util.UnstableApi::class)
class VideoEditorActivity : Activity() {
    private lateinit var uri: Uri
    private lateinit var player: VideoView
    private lateinit var status: TextView
    private lateinit var segmentList: LinearLayout
    private lateinit var exportButton: Button
    private var duration = 0L
    private var start = 0L
    private var end = 0L
    private data class Segment(val from: Long, val to: Long)
    private val cuts = mutableListOf<Long>()
    private val deleted = mutableSetOf<Int>()
    private val worker = Executors.newSingleThreadExecutor()
    private var transformer: Transformer? = null
    private var outputTemp: File? = null
    private val progressHolder = androidx.media3.transformer.ProgressHolder()
    private val handler = Handler(Looper.getMainLooper())
    private var timeline: SeekBar? = null
    private val progressTick = object : Runnable { override fun run() { if (::player.isInitialized && player.isPlaying) { timeline?.progress = (player.currentPosition.toLong() * 10000 / duration).toInt(); status.text = "${format(player.currentPosition.toLong())} / ${format(duration)} · selección ${format(end-start)}" }; handler.postDelayed(this, 400) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uri = Uri.parse(intent.getStringExtra(EXTRA_URI) ?: run { finish(); return })
        val retriever = MediaMetadataRetriever()
        duration = try { retriever.setDataSource(this, uri); retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } finally { retriever.release() }
        if (duration <= 0) { Toast.makeText(this, "No se pudo leer la duración", Toast.LENGTH_LONG).show(); finish(); return }
        end = duration
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 18); setBackgroundColor(Color.rgb(12,12,18)) }
        fun label(text: String) = TextView(this).apply { this.text = text; setTextColor(Color.WHITE); textSize = 16f }
        root.addView(label("Editar vídeo · ${format(duration)}"))
        player = VideoView(this)
        root.addView(player, LinearLayout.LayoutParams(-1, 0, 1f))
        player.setMediaController(MediaController(this).apply { setAnchorView(player) })
        player.setVideoURI(uri)
        player.setOnPreparedListener { it.isLooping = false; it.start(); handler.post(progressTick) }
        player.setOnCompletionListener { player.seekTo(start.toInt()); player.start() }
        val seek = SeekBar(this).apply { max = 10000 }
        timeline = seek
        root.addView(label("Vista previa · toca la línea de tiempo para buscar")); root.addView(seek)
        seek.setOnSeekBarChangeListener(listener { player.seekTo((duration * it / 10000).toInt()) })
        val startBar = SeekBar(this).apply { max = 10000 }
        val endBar = SeekBar(this).apply { max = 10000; progress = 10000 }
        root.addView(label("Inicio")); root.addView(startBar); root.addView(label("Fin")); root.addView(endBar)
        startBar.setOnSeekBarChangeListener(listener { start = duration * it / 10000; refreshSegments() })
        endBar.setOnSeekBarChangeListener(listener { end = duration * it / 10000; refreshSegments() })
        root.addView(Button(this).apply { text = "Dividir en la posición actual"; setOnClickListener { val p = player.currentPosition.toLong(); if (p in 1 until duration && cuts.none { kotlin.math.abs(it-p)<500 }) { cuts.add(p); cuts.sort(); refreshSegments() } } })
        segmentList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(segmentList) }, LinearLayout.LayoutParams(-1, 150))
        status = label("Selección: ${format(end-start)}"); root.addView(status)
        exportButton = Button(this).apply { text = "Exportar vídeo"; setOnClickListener { export() } }; root.addView(exportButton)
        setContentView(root)
    }

    private fun listener(onProgress: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) { if (fromUser) onProgress(progress) }
        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    }

    private fun refreshSegments() {
        start = start.coerceIn(0, duration-1); end = end.coerceIn(start+1, duration)
        val points = (listOf(start) + cuts.filter { it > start && it < end } + listOf(end)).distinct().sorted()
        val rows = points.zipWithNext().map { Segment(it.first, it.second) }
        segmentList.removeAllViews(); deleted.clear()
        rows.forEachIndexed { i, seg ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(TextView(this).apply { text = "Parte ${i+1}: ${format(seg.from)}–${format(seg.to)}"; setTextColor(Color.WHITE) }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(CheckBox(this).apply { text = "Quitar"; setTextColor(Color.WHITE); setOnCheckedChangeListener { _, checked -> if (checked) deleted.add(i) else deleted.remove(i) } })
            segmentList.addView(row)
        }
        status.text = "Selección: ${format(end-start)} · ${rows.size} segmentos"
    }

    private fun export() {
        val points = (listOf(start) + cuts.filter { it > start && it < end } + listOf(end)).distinct().sorted()
        val ranges = points.zipWithNext().filterIndexed { i, _ -> i !in deleted }
        if (ranges.isEmpty()) { Toast.makeText(this, "Deja al menos un segmento", Toast.LENGTH_SHORT).show(); return }
        exportButton.isEnabled = false; status.text = "Preparando exportación…"
        worker.execute {
            try {
                val edits = ranges.map { (from, to) ->
                    val clip = MediaItem.Builder().setUri(uri).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(from).setEndPositionMs(to).build()).build()
                    EditedMediaItem.Builder(clip).build()
                }
                val composition = Composition.Builder(listOf(EditedMediaItemSequence.Builder(edits).build())).build()
                val temp = File(cacheDir, "edit-${System.currentTimeMillis()}.mp4"); outputTemp = temp
                transformer = Transformer.Builder(this).addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) { publish(temp) }
                    override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                        runOnUiThread { status.text = "Error al exportar: ${exception.localizedMessage ?: "formato no compatible"}"; exportButton.isEnabled = true }; temp.delete()
                    }
                }).build()
                transformer!!.start(composition, temp.absolutePath)
                runOnUiThread { status.text = "Exportando… 0%"; handler.post(progressTick) }
            } catch (e: Exception) { runOnUiThread { status.text = "No se pudo iniciar: ${e.localizedMessage}"; exportButton.isEnabled = true } }
        }
    }

    private fun publish(temp: File) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "SmoothRec-Edit-${System.currentTimeMillis()}.mp4"); put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/SmoothRec"); put(MediaStore.MediaColumns.IS_PENDING, 1) }
                else { val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "SmoothRec"); dir.mkdirs(); put(MediaStore.MediaColumns.DATA, File(dir, "SmoothRec-Edit-${System.currentTimeMillis()}.mp4").absolutePath) }
            }
            val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val out = contentResolver.insert(collection, values) ?: error("No hay espacio o no se pudo crear el archivo")
            contentResolver.openOutputStream(out)?.use { output -> FileInputStream(temp).use { it.copyTo(output) } } ?: error("No se pudo guardar")
            if (Build.VERSION.SDK_INT >= 29) contentResolver.update(out, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            temp.delete(); runOnUiThread { status.text = "Exportación guardada en Movies/SmoothRec"; exportButton.isEnabled = true; Toast.makeText(this, "Vídeo exportado", Toast.LENGTH_LONG).show() }
        } catch (e: Exception) { temp.delete(); runOnUiThread { status.text = "Error al guardar: ${e.localizedMessage}"; exportButton.isEnabled = true } }
    }

    override fun onDestroy() { transformer?.cancel(); player.stopPlayback(); worker.shutdownNow(); outputTemp?.delete(); super.onDestroy() }
    private fun format(ms: Long) = String.format(java.util.Locale.US, "%02d:%02d", ms/60000, ms/1000%60)
    companion object { const val EXTRA_URI = "video_uri" }
}
