package com.morepp461.mlbbmanager.editor

import com.google.gson.JsonParser
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.io.File
import java.nio.file.Files
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = SwingUtilities.invokeLater { DatabaseEditorWindow().isVisible = true }

private class DatabaseEditorWindow : JFrame("MLBB Manager • Database Editor") {
    private val editor = JTextArea()
    private val status = JLabel("Open a community package ZIP to begin.")
    private val tabs = JTabbedPane()
    private var assets: Map<String, ByteArray> = emptyMap()

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        minimumSize = Dimension(1000, 680)
        setSize(1280, 820)
        setLocationRelativeTo(null)
        editor.tabSize = 2
        val toolbar = JPanel(FlowLayout(FlowLayout.LEFT)).apply {
            add(button("Open ZIP") { openPackage() })
            add(button("Save Draft") { saveDraft() })
            add(button("Validate") { validatePackage() })
            add(button("Export ZIP") { exportPackage() })
            add(button("Compare") { comparePackage() })
            add(button("Duplicate") { duplicatePackage() })
            add(button("Add Asset") { addAsset() })
            add(button("Remove Asset") { removeAsset() })
        }
        listOf("Dashboard","People","Organizations","Teams & Academy","Facilities","Staff","Competitions","Heroes","History","Assets","Validation","Export").forEach {
            tabs.addTab(it, JScrollPane(JTextArea("Open a package to inspect $it.").apply { isEditable = false }))
        }
        val split = JSplitPane(JSplitPane.VERTICAL_SPLIT, JScrollPane(editor), tabs).apply { resizeWeight = 0.78; dividerLocation = 560 }
        contentPane.layout = BorderLayout(8, 8)
        contentPane.add(toolbar, BorderLayout.NORTH)
        contentPane.add(split, BorderLayout.CENTER)
        contentPane.add(status, BorderLayout.SOUTH)
    }

    private fun button(label: String, action: () -> Unit) = JButton(label).apply {
        addActionListener { runCatching(action).onFailure { showError(it.message ?: "Operation failed") } }
    }
    private fun chooseZip(save: Boolean): File? {
        val chooser = JFileChooser().apply {
            fileFilter = FileNameExtensionFilter("MLBB Manager package (*.zip)", "zip")
            if (save) selectedFile = File("community-package.zip")
        }
        val result = if (save) chooser.showSaveDialog(this) else chooser.showOpenDialog(this)
        if (result != JFileChooser.APPROVE_OPTION) return null
        val file = chooser.selectedFile
        return if (save && !file.name.endsWith(".zip", true)) File(file.parentFile, file.name + ".zip") else file
    }
    private fun openPackage() {
        val file = chooseZip(false) ?: return
        val loaded = PackageArchiveCodec.read(file)
        editor.text = loaded.json
        assets = loaded.assets
        refreshSections()
        status.text = "Loaded ${file.name} • ${assets.size} assets"
    }
    private fun saveDraft() {
        val chooser = JFileChooser().apply { fileFilter = FileNameExtensionFilter("JSON draft", "json"); selectedFile = File("community-package-draft.json") }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
        Files.writeString(chooser.selectedFile.toPath(), editor.text)
        status.text = "Draft saved: ${chooser.selectedFile.name}"
    }
    private fun validatePackage() {
        val issues = PackageArchiveCodec.validate(editor.text, assets)
        refreshSections()
        if (issues.isEmpty()) {
            status.text = "Validation passed."
            JOptionPane.showMessageDialog(this, "Package validation passed.", "Validation", JOptionPane.INFORMATION_MESSAGE)
        } else {
            status.text = "Validation found ${issues.size} issue(s)."
            JOptionPane.showMessageDialog(this, issues.joinToString("\n"), "Validation issues", JOptionPane.WARNING_MESSAGE)
        }
    }
    private fun exportPackage() {
        val file = chooseZip(true) ?: return
        PackageArchiveCodec.write(file, editor.text, assets)
        status.text = "Exported ${file.name} • ${assets.size} assets"
        JOptionPane.showMessageDialog(this, "Package exported successfully.", "Export", JOptionPane.INFORMATION_MESSAGE)
    }
    private fun duplicatePackage() {
        if (editor.text.isBlank()) {
            showError("Open a package before duplicating it.")
            return
        }
        val suggested = runCatching {
            val root = JsonParser.parseString(editor.text).asJsonObject
            root.getAsJsonObject("manifest").get("package_id").asString + ".copy"
        }.getOrDefault("community.copy")
        val newId = JOptionPane.showInputDialog(this, "New package ID", suggested)?.trim().orEmpty()
        if (newId.isBlank()) return
        val duplicated = PackageArchiveCodec.duplicate(editor.text, newId)
        editor.text = duplicated
        refreshSections()
        status.text = "Created editable duplicate $newId. Save Draft or Export ZIP to keep it."
    }
    private fun comparePackage() {
        val file = chooseZip(false) ?: return
        val other = PackageArchiveCodec.read(file)
        JOptionPane.showMessageDialog(this, PackageArchiveCodec.compare(editor.text, other.json).joinToString("\n"), "Package comparison", JOptionPane.INFORMATION_MESSAGE)
    }
    private fun addAsset() {
        val chooser = JFileChooser().apply { fileFilter = FileNameExtensionFilter("Images (PNG/JPG/WebP)", "png","jpg","jpeg","webp") }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
        val file = chooser.selectedFile
        require(file.length() <= 10L * 1024 * 1024) { "Asset exceeds 10 MiB" }
        assets = assets + ("assets/${file.name}" to Files.readAllBytes(file.toPath()))
        refreshSections()
        status.text = "Added asset: ${file.name}"
    }
    private fun removeAsset() {
        if (assets.isEmpty()) {
            showError("No package assets are attached.")
            return
        }
        val selected = JOptionPane.showInputDialog(
            this,
            "Choose an asset to remove from this draft",
            "Remove package asset",
            JOptionPane.PLAIN_MESSAGE,
            null,
            assets.keys.sorted().toTypedArray(),
            assets.keys.sorted().first()
        ) as? String ?: return
        assets = assets - selected
        refreshSections()
        status.text = "Removed $selected from the editable draft."
    }
    private fun refreshSections() {
        val counts = runCatching { PackageArchiveCodec.sectionSummary(editor.text, assets) }.getOrElse { emptyMap() }
        val root = runCatching { JsonParser.parseString(editor.text).asJsonObject }.getOrNull()
        val manifest = root?.getAsJsonObject("manifest")
        val packageName = manifest?.get("package_id")?.asString ?: "Unknown package"
        val version = manifest?.get("version")?.asString ?: "?"
        val content = listOf(
            "Package: $packageName\nVersion: $version\nAssets: ${assets.size}\n\nEdit package records in the JSON editor. Preserve source, author and license provenance.",
            "Players: ${counts["players"] ?: 0}\nOwners: ${counts["owners"] ?: 0}\nStaff: ${counts["staff"] ?: 0}",
            "Organizations: ${counts["organizations"] ?: 0}",
            "Teams: ${counts["teams"] ?: 0}\nRegistrations: ${counts["roster_registrations"] ?: 0}",
            "Facilities: ${counts["facilities"] ?: 0}",
            "Staff: ${counts["staff"] ?: 0}\nAttributes: ${counts["staff_attributes"] ?: 0}",
            "Competition metadata: ${counts["competitions"] ?: 0}\nOfficial rules and slot counts are immutable.",
            "Heroes: ${counts["heroes"] ?: 0}\nProficiency records: ${counts["player_hero_proficiency"] ?: 0}",
            "News: ${counts["news_items"] ?: 0}\nRivalries: ${counts["rivalries"] ?: 0}\nAwards: ${counts["awards"] ?: 0}\nHall of Fame: ${counts["hall_of_fame_entries"] ?: 0}\nRecords: ${counts["records"] ?: 0}\nHistory entries retain package provenance.",
            assets.keys.sorted().joinToString("\n").ifBlank { "No assets attached." },
            PackageArchiveCodec.validate(editor.text, assets).joinToString("\n").ifBlank { "No validation issues." },
            "Export produces one ZIP with package.json and optional validated assets."
        )
        for (index in 0 until tabs.tabCount) tabs.setComponentAt(index, JScrollPane(JTextArea(content[index]).apply { isEditable = false; lineWrap = true; wrapStyleWord = true }))
    }
    private fun showError(message: String) {
        status.text = message
        JOptionPane.showMessageDialog(this, message, "Database Editor", JOptionPane.ERROR_MESSAGE)
    }
}
