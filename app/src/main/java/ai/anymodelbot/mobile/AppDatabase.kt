package ai.anymodelbot.mobile
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Agent(val id: Long, val name: String, val prompt: String, val model: String)
data class ChatMessage(val role: String, val content: String)
data class MemoryItem(val id: Long, val content: String)
data class SkillItem(val id: Long, val name: String, val enabled: Boolean)

class AppDatabase(context: Context) : SQLiteOpenHelper(context, "anymodelbot-mobile.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE agents(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,prompt TEXT NOT NULL,model TEXT NOT NULL)")
        db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY AUTOINCREMENT,agent_id INTEGER NOT NULL,role TEXT NOT NULL,content TEXT NOT NULL,created_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE memories(id INTEGER PRIMARY KEY AUTOINCREMENT,agent_id INTEGER NOT NULL,content TEXT NOT NULL)")
        db.execSQL("CREATE TABLE skills(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,content TEXT NOT NULL,enabled INTEGER NOT NULL DEFAULT 1)")
        listOf(
            arrayOf("Assistant","You are a helpful personal AI assistant. Be accurate, clear and concise.",""),
            arrayOf("Researcher","You are a careful research assistant. Separate verified facts from uncertainty.","gpt-4o-mini"),
            arrayOf("Developer","You are a software engineering assistant. Explain trade-offs and provide testable code.","gpt-4o-mini")
        ).forEach { row -> db.insert("agents", null, ContentValues().apply { put("name",row[0]); put("prompt",row[1]); put("model",row[2]) }) }
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if(oldVersion<2) {
            // Existing agents inherit the provider's global model until the user sets an override.
            db.execSQL("UPDATE agents SET model=''")
        }
    }
    fun agents(): List<Agent> {
        val out=mutableListOf<Agent>()
        readableDatabase.rawQuery("SELECT id,name,prompt,model FROM agents ORDER BY id",null).use { c ->
            while(c.moveToNext()) out += Agent(c.getLong(0),c.getString(1),c.getString(2),c.getString(3))
        }; return out
    }
    fun addAgent(name:String,prompt:String,model:String="") { writableDatabase.insert("agents",null,ContentValues().apply { put("name",name); put("prompt",prompt); put("model",model) }) }
    fun updateAgent(id:Long,name:String,prompt:String,model:String) {
        writableDatabase.update("agents",ContentValues().apply { put("name",name); put("prompt",prompt); put("model",model) },"id=?",arrayOf(id.toString()))
    }
    fun deleteAgent(id:Long):Long? {
        val count=readableDatabase.rawQuery("SELECT COUNT(*) FROM agents",null).use { c -> if(c.moveToFirst()) c.getInt(0) else 0 }
        if(count<=1) return null
        writableDatabase.delete("messages","agent_id=?",arrayOf(id.toString()))
        writableDatabase.delete("memories","agent_id=?",arrayOf(id.toString()))
        writableDatabase.delete("agents","id=?",arrayOf(id.toString()))
        return agents().firstOrNull()?.id
    }
    fun messages(id:Long):List<ChatMessage> {
        val out=mutableListOf<ChatMessage>()
        readableDatabase.rawQuery("SELECT role,content FROM messages WHERE agent_id=? ORDER BY id DESC LIMIT 30",arrayOf(id.toString())).use { c ->
            while(c.moveToNext()) out.add(0,ChatMessage(c.getString(0),c.getString(1)))
        }; return out
    }
    fun addMessage(id:Long,role:String,content:String) { writableDatabase.insert("messages",null,ContentValues().apply { put("agent_id",id); put("role",role); put("content",content); put("created_at",System.currentTimeMillis()) }) }
    fun addMemory(id:Long,content:String) { writableDatabase.insert("memories",null,ContentValues().apply { put("agent_id",id); put("content",content) }) }
    fun memoryItems(agentId:Long):List<MemoryItem> {
        val out=mutableListOf<MemoryItem>()
        readableDatabase.rawQuery("SELECT id,content FROM memories WHERE agent_id=? ORDER BY id DESC",arrayOf(agentId.toString())).use { c ->
            while(c.moveToNext()) out += MemoryItem(c.getLong(0),c.getString(1))
        }
        return out
    }
    fun deleteMemory(id:Long) { writableDatabase.delete("memories","id=?",arrayOf(id.toString())) }
    fun clearMessages(agentId:Long) { writableDatabase.delete("messages","agent_id=?",arrayOf(agentId.toString())) }
    fun memories(id:Long):String {
        val out=mutableListOf<String>()
        readableDatabase.rawQuery("SELECT content FROM memories WHERE agent_id=? ORDER BY id DESC LIMIT 30",arrayOf(id.toString())).use { c -> while(c.moveToNext()) out += c.getString(0) }
        return out.reversed().joinToString("\n")
    }
    fun addSkill(name:String,content:String) { writableDatabase.insert("skills",null,ContentValues().apply { put("name",name); put("content",content.take(20000)); put("enabled",1) }) }
    fun skills():List<SkillItem> {
        val out=mutableListOf<SkillItem>()
        readableDatabase.rawQuery("SELECT id,name,enabled FROM skills ORDER BY name",null).use { c ->
            while(c.moveToNext()) out += SkillItem(c.getLong(0),c.getString(1),c.getInt(2)==1)
        }
        return out
    }
    fun setSkillEnabled(id:Long,enabled:Boolean) {
        writableDatabase.update("skills",ContentValues().apply { put("enabled",if(enabled) 1 else 0) },"id=?",arrayOf(id.toString()))
    }
    fun deleteSkill(id:Long) { writableDatabase.delete("skills","id=?",arrayOf(id.toString())) }
    fun skillText():String {
        val out=mutableListOf<String>()
        readableDatabase.rawQuery("SELECT name,content FROM skills WHERE enabled=1",null).use { c -> while(c.moveToNext()) out += "Skill: "+c.getString(0)+"\n"+c.getString(1) }
        return out.joinToString("\n\n").take(24000)
    }
}
