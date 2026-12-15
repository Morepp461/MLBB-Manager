package com.morepp461.mlbbmanager
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.security.MessageDigest

data class PackageImportResult(val packageId:String,val version:String,val importedCounts:Map<String,Int>,val checksumSha256:String)

/** Atomic community-content importer; competition rules and team-slot configuration are forbidden. */
class DatabasePackageImporter(private val db:SQLiteDatabase) {
    fun importJson(json:String):PackageImportResult {
        require(json.toByteArray(Charsets.UTF_8).size<=20*1024*1024) { "Package exceeds 20 MiB" }
        val root=JSONObject(json); val m=root.getJSONObject("manifest")
        val id=m.getString("package_id").trim(); val version=m.getString("version").trim()
        val schema=m.getInt("content_schema_version"); val license=m.getString("license_id").trim()
        val source=m.getString("source_name").trim()
        require(ID.matches(id)) { "Invalid package id" }
        require(SEMVER.matches(version)) { "Invalid semantic version" }
        require(schema==1) { "Unsupported content schema" }
        require(license.isNotBlank()&&source.isNotBlank()) { "License and source provenance are required" }
        require(!root.has("competition_rules")&&!root.has("team_slots")&&!root.has("slot_configuration")) {
            "Community packages cannot modify competition rules or team slots"
        }
        val checksum=MessageDigest.getInstance("SHA-256").digest(json.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val sourceId="package:$id"; val counts=linkedMapOf<String,Int>()
        db.beginTransaction()
        try {
            db.insertOrThrow("data_sources",null,ContentValues().apply {
                put("source_id",sourceId); put("source_name",source)
                put("source_url",m.optString("source_url").takeIf { it.isNotBlank() })
                put("license_id",license); put("retrieved_at",System.currentTimeMillis()); put("notes",m.optString("attribution"))
            })
            db.insertOrThrow("database_packages",null,ContentValues().apply {
                put("package_id",id); put("version",version); put("content_schema_version",schema)
                put("min_game_version",m.getString("min_game_version"))
                put("max_game_version",m.optString("max_game_version").takeIf { it.isNotBlank() })
                put("source_id",sourceId); put("license_id",license); put("checksum_sha256",checksum)
                put("author",m.optString("author")); put("created_at",System.currentTimeMillis()); put("is_active",0)
            })
            counts["organizations"]=rows(root,"organizations") { r -> ContentValues().apply {
                put("id",recordId(r)); put("name",required(r,"name",100))
                put("short_name",r.optString("short_name").takeIf { it.isNotBlank() })
                put("country_id",r.optString("country_id").takeIf { it.isNotBlank() })
                put("founded_year",if(r.has("founded_year")) r.getInt("founded_year") else null)
                put("is_fictional",if(r.optBoolean("is_fictional",false)) 1 else 0)
                put("source_id",sourceId); put("package_id",id)
            } }
            counts["teams"]=rows(root,"teams") { r ->
                val type=required(r,"team_type",10); require(type=="FIRST"||type=="ACADEMY") { "Invalid team type" }
                ContentValues().apply {
                    put("id",recordId(r)); put("organization_id",required(r,"organization_id",80))
                    put("name",required(r,"name",100)); put("team_type",type)
                    put("country_id",r.optString("country_id").takeIf { it.isNotBlank() })
                    put("is_active",if(r.optBoolean("is_active",true)) 1 else 0)
                    put("source_id",sourceId); put("package_id",id)
                }
            }
            counts["players"]=rows(root,"players") { r -> ContentValues().apply {
                put("id",recordId(r)); put("display_name",required(r,"display_name",80))
                put("birth_date",r.optString("birth_date").takeIf { it.isNotBlank() })
                put("nationality_country_id",r.optString("nationality_country_id").takeIf { it.isNotBlank() })
                put("primary_role_id",r.optString("primary_role_id").takeIf { it.isNotBlank() })
                put("is_active",if(r.optBoolean("is_active",true)) 1 else 0)
                put("is_fictional",if(r.optBoolean("is_fictional",false)) 1 else 0)
                put("source_id",sourceId); put("package_id",id)
            } }
            counts["heroes"]=rows(root,"heroes") { r -> ContentValues().apply {
                put("id",recordId(r)); put("display_name",required(r,"display_name",80))
                put("is_active",if(r.optBoolean("is_active",true)) 1 else 0)
                put("source_id",sourceId); put("package_id",id)
            } }
            counts["staff"]=rows(root,"staff") { r -> ContentValues().apply {
                put("id",recordId(r)); put("display_name",required(r,"display_name",80))
                put("specialization",required(r,"specialization",60))
                put("country_id",r.optString("country_id").takeIf { it.isNotBlank() })
                put("is_fictional",if(r.optBoolean("is_fictional",false)) 1 else 0)
                put("source_id",sourceId); put("package_id",id)
            } }
            counts["competitions"]=rows(root,"competitions") { r -> ContentValues().apply {
                put("id",recordId(r)); put("name",required(r,"name",120))
                put("region_id",r.optString("region_id").takeIf { it.isNotBlank() })
                put("country_id",r.optString("country_id").takeIf { it.isNotBlank() })
                put("tier",r.optString("tier","PRO")); put("is_active",if(r.optBoolean("is_active",true)) 1 else 0)
                put("source_id",sourceId); put("package_id",id)
            } }
            db.execSQL("INSERT INTO import_history(package_id,package_version,checksum_sha256,imported_at,result) VALUES(?,?,?,?,?)",
                arrayOf(id,version,checksum,System.currentTimeMillis(),"SUCCESS"))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return PackageImportResult(id,version,counts,checksum)
    }
    private fun rows(root:JSONObject,table:String,map:(JSONObject)->ContentValues):Int {
        val a=root.optJSONArray(table)?:return 0
        require(a.length()<=50_000) { "Too many $table records" }
        for(i in 0 until a.length()) db.insertOrThrow(table,null,map(a.getJSONObject(i)))
        return a.length()
    }
    private fun recordId(r:JSONObject)=required(r,"id",80).also { require(ID.matches(it)) { "Invalid record id" } }
    private fun required(r:JSONObject,key:String,max:Int)=r.getString(key).trim().also {
        require(it.isNotBlank()&&it.length<=max) { "Invalid $key" }
    }
    companion object {
        private val ID=Regex("^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$")
        private val SEMVER=Regex("^\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9.-]+)?$")
    }
}
