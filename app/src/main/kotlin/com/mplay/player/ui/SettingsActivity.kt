package com.mplay.player.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import com.mplay.player.Prefs
import com.mplay.player.R
import com.mplay.player.databinding.ActivitySettingsBinding
import com.mplay.player.library.ArtLoader
import com.mplay.player.library.MusicRepository
import com.mplay.player.lyrics.LyricsRepository

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding

    private val openTree = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val uri = result.data?.data
        if (uri == null) {
            toast(R.string.folder_denied)
            return@registerForActivityResult
        }
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Prefs.setFolderTree(this, uri)
            MusicRepository.invalidate()
            LyricsRepository.invalidate()
            ArtLoader.clearCache()
            toast(R.string.folder_saved)
            renderFolder()
        } catch (_: SecurityException) {
            toast(R.string.folder_denied)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.backButton.setOnClickListener { finish() }
        binding.chooseFolder.setOnClickListener { pickFolder() }
        binding.clearFolder.setOnClickListener { clearFolder() }
        val font = Prefs.fontSp(this)
        binding.fontSeek.progress = (font - 14f).toInt().coerceIn(0, 22)
        binding.fontValue.text = "${font.toInt()} sp"
        binding.fontSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = 14f + progress
                binding.fontValue.text = "${value.toInt()} sp"
                if (fromUser) Prefs.setFontSp(this@SettingsActivity, value)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        binding.keepSwitch.isChecked = Prefs.keepScreenOn(this)
        binding.keepSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.setKeepScreenOn(this, checked)
        }
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
        binding.version.text = getString(R.string.version_label, version)
        renderFolder()
    }

    private fun pickFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            Prefs.folderTree(this@SettingsActivity)?.let { current ->
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, current)
            }
        }
        try {
            openTree.launch(intent)
        } catch (_: Exception) {
            toast(R.string.folder_denied)
        }
    }

    private fun clearFolder() {
        val uri = Prefs.folderTree(this)
        if (uri != null) {
            try {
                contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Permission was already gone.
            }
        }
        Prefs.clearFolderTree(this)
        MusicRepository.invalidate()
        LyricsRepository.invalidate()
        ArtLoader.clearCache()
        toast(R.string.folder_cleared)
        renderFolder()
    }

    private fun renderFolder() {
        val uri = Prefs.folderTree(this)
        if (uri == null) {
            binding.folderStatus.setText(R.string.folder_none)
            return
        }
        if (!Prefs.hasFolderAccess(this, uri)) {
            binding.folderStatus.setText(R.string.folder_lost)
            return
        }
        val name = runCatching { DocumentFile.fromTreeUri(this, uri)?.name }.getOrNull()
        binding.folderStatus.text = name ?: uri.lastPathSegment ?: getString(R.string.folder_saved)
    }

    private fun toast(res: Int) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
    }
}
