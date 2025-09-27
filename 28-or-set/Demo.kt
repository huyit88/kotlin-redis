import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.RedisClient
import io.lettuce.core.ScanArgs
import io.lettuce.core.ScanCursor
import com.example.shared.RedisHelper
import com.example.shared.RedisConfig

fun main(){
    val client1 = RedisClient.create(RedisConfig.CONN1)
    val conn1 = client1.connect()
    

    val client2 = RedisClient.create(RedisConfig.CONN2)
    val conn2 = client2.connect()

    try{
        val cmds1 = conn1.sync()
        val orset1 = CrdtORSet(cmds1)
        val cmds2 = conn2.sync()
        val orset2 = CrdtORSet(cmds2)
        cmds1.flushall()
        cmds2.flushall()

        orset1.add("fruits", "apple")
        orset1.add("fruits", "grape")
        orset2.add("fruits", "apple")
        orset2.add("fruits", "orange")

        println("orset1:members:" +orset1.members("fruits").toString())
        println("orset1:fruits contains apple:" +orset1.contains("fruits", "grape"))

        println("orset2:members:" +orset2.members("fruits").toString())
        println("orset2:fruits contains apple:" +orset2.contains("fruits", "orange"))

        orset1.remove("fruits", "apple")
        println("orset1:fruits remove apple")
        orset2.remove("fruits", "orange")
        println("orset1:fruits remove orange")
        println("orset1:members:" +orset1.members("fruits").toString())
        println("orset2:members:" +orset2.members("fruits").toString())

        orset1.mergeFromRemote("fruits", cmds2)
        println("orset1:fruits merge orset2:fruits")
        println("orset1:members:" +orset1.members("fruits").toString())
        println("orset2:members:" +orset2.members("fruits").toString())

    }finally{
        conn1.close()
        conn2.close()
    }
    




}

class CrdtORSet(
    private val cmds: RedisCommands<String,String>
){
    private fun addsKey(key: String) = "orset:$key:adds" //hash collection
    private fun removesKey(key: String) = "orset:$key:removes" //set collection

    fun mergeFromRemote(key: String, remoteCmds: RedisCommands<String,String>){
        val ak = addsKey(key)
        val rk = removesKey(key)

        var cursorAdd = ScanCursor.INITIAL
        do{
            val page = remoteCmds.hscan(ak, cursorAdd, ScanArgs.Builder.limit(1000L))
            if(page.map.isNotEmpty()) cmds.hset(ak, page.map)
            cursorAdd = page
        }while(!cursorAdd.isFinished)

        var cursorRemove = ScanCursor.INITIAL
        do{
            val page = remoteCmds.sscan(rk, cursorRemove, ScanArgs.Builder.limit(1000L))
            if(page.values.isNotEmpty()) cmds.sadd(rk, *page.values.toTypedArray())
            cursorRemove = page
        }while(!cursorRemove.isFinished)
    }

    fun members(key: String): Set<String>{
        val ak = addsKey(key)
        val rk = removesKey(key)
        
        val presentElements = mutableSetOf<String>()
        var cursor = ScanCursor.INITIAL

        do{
            val page = cmds.hscan(ak, cursor, ScanArgs.Builder.limit(1000L))
            val fields = page.map.keys
            if(fields.isNotEmpty()){
                val flags: List<Boolean> = cmds.smismember(rk, *fields.toTypedArray())
                fields.zip(flags).forEach{(field, removed)->
                    if(!removed){
                        val element = field.substringBeforeLast(":")
                        presentElements.add(element)
                    }
                }
            }
            cursor = page
        }while(!cursor.isFinished)
        return presentElements
    }

    fun contains(key: String, element: String): Boolean{
        val ak = addsKey(key)
        val rk = removesKey(key)
        repeat(3){            
            cmds.watch(ak)
            try{
                
                val keyTags = getKeyTags(key, element)
                if (keyTags.isEmpty()) return false

                cmds.multi()
                cmds.smismember(rk, *keyTags.toTypedArray())
                val execRes = cmds.exec()
                if(execRes == null || execRes.wasDiscarded()){
                    return@repeat
                }        

                val raw: Any = execRes[0]
                val presentFlags: List<Boolean> = when(raw){
                    is List<*> -> raw.map {v->
                        when(v){
                            is Boolean -> v
                            is Number -> v.toLong() == 1L
                            else -> false
                        }
                    }
                    else -> emptyList()
                }

                return presentFlags.any{!it}
            }finally{
                cmds.unwatch()
            }        
        }    
        error("contains failed after retries")
    }

    fun add(key: String, element: String){
        val ak = addsKey(key)
        val uuid = java.util.UUID.randomUUID().toString()
        cmds.hset(ak, "$element:$uuid", element)
    }

    fun remove(key: String, element: String){
        val ak = addsKey(key)
        val rk = removesKey(key)
        repeat(3){
            cmds.watch(ak)
            try{
                val keys = getKeyTags(key, element)
                if (keys.isEmpty()) {
                    cmds.unwatch() // or rely on finally
                    return
                }
                cmds.multi()
                cmds.sadd(rk, *keys.toTypedArray())
                val execRes = cmds.exec()
                if(execRes != null && !execRes.wasDiscarded()) return
            }finally{
                cmds.unwatch()
            }        
        }    
        error("remove failed after retries")
    }

    private fun getKeyTags(key: String, element: String):List<String>{
        val ak = addsKey(key)
        val keys = mutableListOf<String>()
        var scanCursor = ScanCursor.INITIAL
        do{
            val cursor = cmds.hscan(ak, scanCursor, ScanArgs.Builder.matches("$element:*"))            
            keys +=cursor.map.keys
            scanCursor = cursor
        }while(!scanCursor.isFinished)  
        return keys
    }

}