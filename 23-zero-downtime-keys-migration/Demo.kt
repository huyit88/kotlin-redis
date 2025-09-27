import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.ScanCursor
import io.lettuce.core.ScanArgs
import io.lettuce.core.KeyScanCursor

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()

        val us = UserSession(cmds)

        cmds.set("session:u1", "data1")
        cmds.set("session:u2", "data2")

        val data1 = us.getUserSession("u1")
        println("data1: $data1")

        us.setUserSession("u3", "data3")

        println("cleanUp OldSession keys:" + us.cleanupOldSessions(10))        
    }
}

class UserSession(
    val cmds: RedisCommands<String,String>
){
    private fun oldKey(u: String) = "session:$u"
    private fun curKey(u: String) = "app:session:$u"

    fun getUserSession(userId: String): String?{
        val newK = curKey(userId)        

        cmds.get(newK)?.let{ return it }

        val oldK = oldKey(userId)
        val value = cmds.get(oldK) ?: return null 
        val pttl = cmds.pttl(oldK)
        when{
            pttl > 0 -> cmds.psetex(newK, pttl, value)
            else -> cmds.set(newK, value)
        }

        return value
    }

    fun setUserSession(userId: String, data: String){
        cmds.mset(mapOf(
            curKey(userId) to data,
            oldKey(userId) to data
        ))
    }

    fun cleanupOldSessions(batchSize: Int): Int {
        var total = 0
        var cursor: ScanCursor = ScanCursor.INITIAL
        val args = ScanArgs.Builder.matches("session:*").limit(batchSize.toLong())

        do {
            val scan: KeyScanCursor<String> = cmds.scan(cursor, args)
            val keys = scan.keys
            if (keys.isNotEmpty()) {
                cmds.unlink(*keys.toTypedArray())   // non-blocking delete
                total += keys.size
            }
            cursor = scan
        } while (!scan.isFinished)

        return total
    }
}