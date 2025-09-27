import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.XReadArgs
import io.lettuce.core.XAutoClaimArgs
import io.lettuce.core.StreamMessage
import io.lettuce.core.Consumer
import io.lettuce.core.XGroupCreateArgs
import io.lettuce.core.Range

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()

        val sf = StreamFanout(cmds)
        sf.createGroup("stream", "group1")
        sf.createGroup("stream", "group2")

        sf.publish("stream", mapOf("event" to "moneyChanged", "user" to "u1"))
        sf.publish("stream", mapOf("event" to "moneyChanged", "user" to "u2"))

        val msgs1 = sf.read("stream", "group1", "consumer1", 2);
        val msgs2 = sf.read("stream", "group2", "consumer2", 1);
        msgs1.forEach{m->
            println("consumer 1: Got message id=${m.id}, body=${m.body}")            
            sf.ack("stream", "group1", m.id)
        }
        msgs2.forEach{m->
            println("consumer 2: Got message id=${m.id}, body=${m.body}")            
            sf.ack("stream", "group2", m.id)
        }
        
        // Check pending for each group
        val pending1 = cmds.xpending("stream", "group1")
        val pending2 = cmds.xpending("stream", "group2")
        println("Pending group1: count=${pending1.count}, range=${pending1.messageIds}")
        println("Pending group2: count=${pending2.count}, range=${pending2.messageIds}")
        
        println("lag group1:" + sf.lag("stream", "group1"))
        println("lag group2:" + sf.lag("stream", "group2"))
    }
}

class StreamFanout(
    val cmds: RedisCommands<String,String>
){
    fun publish(stream: String, event: Map<String,String>): String{
        return cmds.xadd(stream, event)
    }

    fun createGroup(stream: String, group: String): Boolean{
        try{
            val args = XGroupCreateArgs.Builder.mkstream(true)
            val res = cmds.xgroupCreate(XReadArgs.StreamOffset.from(stream, "0-0"), group, args)
            return res.equals("OK", ignoreCase = true)
        }catch(e: Exception){
            //group already exist
            println("group existed")
            return true
        }
    }

    fun read(stream: String, group: String, consumer: String, count: Int):List<StreamMessage<String, String>>{
        val out = mutableListOf<StreamMessage<String, String>>()
        val consumer = Consumer.from(group, consumer)
        val xAutoClaimArgs = XAutoClaimArgs<String>().
                                consumer(consumer)
                                .startId("0-0")
                                .count(count.toLong())

        val claimed = cmds.xautoclaim(stream, xAutoClaimArgs)
        if(claimed!=null && !claimed.messages.isNullOrEmpty()){
            out.addAll(claimed.messages.take(count))
        }

        val need = count - out.size
        if(need > 0){
            val fresh = cmds.xreadgroup(
                consumer, 
                XReadArgs.Builder.count(need.toLong()), 
                XReadArgs.StreamOffset.from(stream, ">")
                )
            if (fresh != null) out.addAll(fresh)
        }
        return out
    }

    fun ack(stream: String, group: String, id: String): Long{
        return cmds.xack(stream, group, id)
    }

    fun lag(stream: String, group: String): Long{
        try {
            // Lettuce xinfoGroups returns List<Object> - raw Redis response
            val groups = cmds.xinfoGroups(stream)
            
            for (groupInfo in groups) {
                // groupInfo is java.util.ArrayList with direct index access
                // Redis XINFO GROUPS format: [name, group1, consumers, 1, pending, 0, last-delivered-id, ..., entries-read, 1, lag, 1]
                
                // Fixed indices based on debug findings:
                val nameIndex = 1   // Group name at index 1 (String)
                val lagIndex = 11   // Lag value at index 11 (Long)
                
                // Cast to List for type safety and validate size
                if (groupInfo is List<*> && groupInfo.size > lagIndex) {
                    val groupName = groupInfo[nameIndex].toString()
                    if (groupName == group) {
                        val lagValue = groupInfo[lagIndex]
                        return when (lagValue) {
                            is Number -> lagValue.toLong()
                            is String -> lagValue.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                    }
                }
            }
            
        } catch (e: Exception) {
            println("Error in lag calculation: ${e.message}")
        }
        
        return 0L
    }
}