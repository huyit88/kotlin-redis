import io.lettuce.core.RedisClient
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection
import io.lettuce.core.pubsub.RedisPubSubListener
import com.example.shared.RedisConfig
import com.example.shared.RedisHelper


fun main(){
    val client = RedisClient.create(RedisConfig.CONN)
    val user = User(client)
    val listener : (String, String) -> Unit = { usr, msg ->
        println("[$usr]: $msg")
    }
    user.subscribe("gossip", listener)
    user.subscribe("zvn", listener)

    Thread.sleep(1000)
    user.publish("gossip", "U1", "M1")
    user.publish("zvn", "U1", "M1")
    
    Thread.sleep(1000)
    user.unsubscribe("zvn")

    Thread.sleep(1000)
    user.publish("gossip", "U2", "M2")
    user.publish("zvn", "U2", "M2")

    Thread.sleep(1000)
    user.unsubscribe("zvn")
    user.unsubscribe("gossip")
    user.close()
}

class User(val client: RedisClient){
    private fun roomKey(id: String) = "cr:room:$id"
    private val pubSubConn: StatefulRedisPubSubConnection<String, String> by lazy {
        client.connectPubSub()
    }

    fun subscribe(room: String, listener:(usr: String, message: String)-> Unit){        
        pubSubConn.addListener(object : RedisPubSubListener<String, String> {
            override fun message(channel: String, message: String) {
                val arr = message.split(":", limit=2)
                val usr = arr.getOrNull(0) ?: ""
                val msg = arr.getOrNull(1) ?: ""
                listener(usr, msg)
            }
            override fun message(pattern: String, channel: String, message: String) {}
            override fun subscribed(channel: String, count: Long) {}
            override fun psubscribed(pattern: String, count: Long) {}
            override fun unsubscribed(channel: String, count: Long) {}
            override fun punsubscribed(pattern: String, count: Long) {}
        })

        val rk = roomKey(room)
        pubSubConn.sync().subscribe(rk)
    }

    fun unsubscribe(room: String){
        val rk = roomKey(room)
        pubSubConn.sync().unsubscribe(rk)
    }

    fun publish(room: String, usr: String, msg: String){
        client.connect().use { conn ->
            val cmds = conn.sync()
            cmds.publish(roomKey(room), "$usr:$msg")
        }
    }

    fun close() {
        if (pubSubConn.isOpen) pubSubConn.close()
    }
}