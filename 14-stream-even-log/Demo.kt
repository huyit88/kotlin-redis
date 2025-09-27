import com.example.shared.RedisHelper
import io.lettuce.core.Consumer
import io.lettuce.core.StreamMessage
import io.lettuce.core.XAutoClaimArgs
import io.lettuce.core.XReadArgs
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.RedisCommandExecutionException

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()

        val el = EventLog(cmds)

        var res = el.publish("stream", "data1")
        println(res)

        res = el.publish("stream", "data2")
        println(res)

        res = el.publish("stream", "data3")
        println(res)

        el.createGroup("stream", "worker")
        el.createGroup("stream", "worker")

        // Now try to read messages after the stream has data
        var msgs = el.readAndClaim("stream", "worker", "consumer1", 2000, 1)
        for (m in msgs) {
            println("consumer 1:Got message id=${m.id}, body=${m.body}")            
        }
        Thread.sleep(1000)
        msgs = el.readAndClaim("stream", "worker", "consumer2", 2000, 1)
        for (m in msgs) {
            println("consumer 2: Got message id=${m.id}, body=${m.body}")            
            el.ack("stream", "worker", m.id)
            println("consumer 2: Send Ack id=${m.id}")
        }
        Thread.sleep(1000)
        msgs = el.readAndClaim("stream", "worker", "consumer3", 2000, 1)
        for (m in msgs) {
            println("consumer 3:Got message id=${m.id}, body=${m.body}")  
            el.ack("stream", "worker", m.id)
            println("consumer 3: Send Ack id=${m.id}")
        }
        msgs = el.readAndClaim("stream", "worker", "consumer1", 2000, 5)
        for (m in msgs) {
            println("consumer 4:Got message id=${m.id}, body=${m.body}")            
        }
    }
}

class EventLog(
    val cmds: RedisCommands<String,String>
){
    private fun streamKey(stream: String) = "el:events:$stream"

    fun publish(stream: String, jsonEvent: String): String{
        val sk = streamKey(stream)
        return cmds.xadd(sk, mapOf(
            "data" to jsonEvent
        ))
    }

    fun createGroup(stream: String, group: String){
        val sk = streamKey(stream)
        try{
            cmds.xgroupCreate(XReadArgs.StreamOffset.from(sk, "0-0"), group)
        }catch(e: RedisCommandExecutionException){
            //group already exist
            println("group existed")
        }
    }

    fun ack(stream: String, group: String, vararg ids: String): Long {
        val sk = streamKey(stream)
        return cmds.xack(sk, group, *ids)
    }

    fun readAndClaim(
        stream: String,
        group: String,
        consumerName: String,
        minIdleMs: Long,
        limit: Int
    ): List<StreamMessage<String, String>> {
        val streamKey = streamKey(stream)
        val consumer = Consumer.from(group, consumerName)
        val out = mutableListOf<StreamMessage<String, String>>()

        // 1) Claim long-idle messages (single pass, COUNT=limit)
        val autoClaimArgs = XAutoClaimArgs<String>()
            .consumer(consumer)
            .minIdleTime(minIdleMs)
            .startId("0-0")
            .count(limit.toLong())
        
        val claimed = cmds.xautoclaim(streamKey, autoClaimArgs)
        if (claimed != null && !claimed.messages.isNullOrEmpty()) {
            out.addAll(claimed.messages.take(limit))
        }
        
        // For now, skip claiming and just read fresh messages

        // 2) Top up with NEW messages if needed
        val need = limit - out.size
        if (need > 0) {
            val fresh = cmds.xreadgroup(
                consumer,
                XReadArgs.Builder.count(need.toLong()),
                XReadArgs.StreamOffset.from(streamKey, ">") // only new entries
            )
            if (fresh != null) out.addAll(fresh)
        }

        return out
    }


}