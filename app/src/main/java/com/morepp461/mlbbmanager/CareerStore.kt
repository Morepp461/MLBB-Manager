package com.morepp461.mlbbmanager
import android.content.ContentValues
import android.content.Context

data class Career(val id:Long,val managerName:String,val organizationName:String,val difficulty:String)
class CareerStore(context:Context):GameDatabase(context) {
    fun createCareer(manager:String,organization:String,difficulty:String):Career {
        require(manager.isNotBlank()) { "GM name must not be blank" }
        require(organization.isNotBlank()) { "Organization name must not be blank" }
        require(difficulty in setOf("Noob","Medium","Proplayer","God")) { "Unsupported difficulty" }
        val name=manager.trim(); val org=organization.trim()
        val values=ContentValues().apply {
            put("manager_name",name); put("organization_name",org); put("difficulty",difficulty)
            put("created_at",System.currentTimeMillis())
        }
        val db=writableDatabase; db.beginTransaction()
        try {
            val id=db.insertOrThrow("careers",null,values); db.setTransactionSuccessful()
            AppLogger.info("Career metadata created: id=$id")
            return Career(id,name,org,difficulty)
        } finally { db.endTransaction() }
    }
    fun loadCareer():Career? {
        readableDatabase.rawQuery("SELECT id,manager_name,organization_name,difficulty FROM careers ORDER BY id DESC LIMIT 1",null).use { c ->
            if(!c.moveToFirst()) return null
            return Career(c.getLong(0),c.getString(1),c.getString(2),c.getString(3))
        }
    }
}
