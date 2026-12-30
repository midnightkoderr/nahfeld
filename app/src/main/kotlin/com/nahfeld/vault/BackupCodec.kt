package com.nahfeld.vault

import com.nahfeld.automation.Action
import com.nahfeld.automation.ActionCodec
import com.nahfeld.automation.AutomationTrigger
import com.nahfeld.nfc.MemoryDump
import com.nahfeld.nfc.hexToBytes
import com.nahfeld.nfc.toHex
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** @property images the files that the automations show, by name */
class BackupContent(
    val createdAt: Long,
    val tags: List<TagEntity>,
    val automations: List<AutomationEntity>,
    val images: Map<String, ByteArray>,
)

/** The JSON file of a backup, encrypted if there is a passphrase. */
object BackupCodec {
    private const val FORMAT = "nahfeld-backup"
    private const val ENCRYPTED_FORMAT = "nahfeld-backup-encrypted"
    private const val VERSION = 1

    fun encode(content: BackupContent, passphrase: String?): ByteArray {
        val plain = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", content.createdAt)
            .put("tags", JSONArray(content.tags.map(::tagToJson)))
            .put("automations", JSONArray(content.automations.map(::automationToJson)))
            .put(
                "images",
                JSONObject().apply { content.images.forEach { (name, bytes) -> put(name, bytes.toBase64()) } },
            )
            .toString(2).toByteArray()
        if (passphrase == null) return plain
        val envelope = JSONObject().put("format", ENCRYPTED_FORMAT).put("version", VERSION)
        BackupCrypto.encrypt(plain, passphrase, envelope)
        return envelope.toString(2).toByteArray()
    }

    /**
     * Row IDs are not part of a backup, so they are 0.
     *
     * @throws IllegalArgumentException if this is not a backup, or if it is damaged or from a newer version
     * @throws WrongPassphraseException also if the backup is encrypted and [passphrase] is null
     */
    fun decode(bytes: ByteArray, passphrase: String?): BackupContent = try {
        val outer = JSONObject(bytes.toString(Charsets.UTF_8))
        if (outer.optString("format") == ENCRYPTED_FORMAT) {
            checkVersion(outer)
            val plain = BackupCrypto.decrypt(outer, passphrase ?: throw WrongPassphraseException())
            decodePlain(JSONObject(plain.toString(Charsets.UTF_8)))
        } else {
            decodePlain(outer)
        }
    } catch (e: JSONException) {
        throw IllegalArgumentException("Damaged backup", e)
    }

    private fun checkVersion(json: JSONObject) =
        require(json.getInt("version") in 1..VERSION) { "Backup from a newer version" }

    private fun decodePlain(json: JSONObject): BackupContent {
        require(json.optString("format") == FORMAT) { "Not a backup" }
        checkVersion(json)
        val images = json.getJSONObject("images")
        return BackupContent(
            json.getLong("createdAt"),
            json.getJSONArray("tags").objects().map(::tagFromJson),
            json.getJSONArray("automations").objects().map(::automationFromJson),
            images.keys().asSequence().associateWith { name ->
                require(Action.isImageName(name)) { "Bad image name" }
                images.getString(name).fromBase64()
            },
        )
    }

    private fun tagToJson(tag: TagEntity) = JSONObject()
        .put("nickname", tag.nickname)
        .put("folder", tag.folder)
        .put("uid", tag.uid)
        .put("chip", tag.chip)
        .put("techs", tag.techs)
        .put("atqa", tag.atqa)
        .put("sak", tag.sak)
        .put("ndefMessage", tag.ndefMessage?.toHex())
        .put("maxNdefSize", tag.maxNdefSize)
        .put("writable", tag.writable)
        .put("memory", tag.memory?.let { JSONArray(it.lines()) })
        .put("memoryUnitSize", tag.memoryUnitSize)
        .put("savedAt", tag.savedAt)

    private fun tagFromJson(json: JSONObject): TagEntity {
        val unitSize = json.optional("memoryUnitSize", JSONObject::getInt)
        val memory = json.optional("memory", JSONObject::getJSONArray)?.let { lines ->
            requireNotNull(unitSize) { "Memory without unit size" }
            MemoryDump.decode(unitSize, List(lines.length(), lines::getString).joinToString("\n")).encode()
        }
        return TagEntity(
            nickname = json.getString("nickname"),
            folder = json.getString("folder"),
            uid = json.getString("uid").also(String::hexToBytes),
            chip = json.getString("chip"),
            techs = json.getString("techs"),
            atqa = json.optional("atqa", JSONObject::getString)?.also(String::hexToBytes),
            sak = json.optional("sak", JSONObject::getInt),
            ndefMessage = json.optional("ndefMessage", JSONObject::getString)?.hexToBytes(),
            maxNdefSize = json.optional("maxNdefSize", JSONObject::getInt),
            writable = json.optional("writable", JSONObject::getBoolean),
            memory = memory,
            memoryUnitSize = unitSize,
            savedAt = json.getLong("savedAt"),
        )
    }

    private fun automationToJson(automation: AutomationEntity) = JSONObject()
        .put("key", automation.key)
        .put("name", automation.name)
        .put("actions", JSONArray(automation.actions))

    private fun automationFromJson(json: JSONObject) = AutomationEntity(
        key = json.getString("key").also { require(AutomationTrigger.isKey(it)) { "Bad key" } },
        name = json.getString("name"),
        actions = ActionCodec.encode(ActionCodec.decode(json.getJSONArray("actions").toString())),
    )

    private fun JSONArray.objects() = List(length(), ::getJSONObject)

    private fun <T> JSONObject.optional(name: String, read: JSONObject.(String) -> T): T? =
        if (isNull(name)) null else read(name)
}
