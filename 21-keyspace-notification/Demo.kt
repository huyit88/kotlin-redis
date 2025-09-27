import com.example.shared.RedisHelper
import com.example.shared.RedisConfig
import io.lettuce.core.RedisClient
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection
import io.lettuce.core.pubsub.RedisPubSubListener

fun main(){
    val client = RedisClient.create(RedisConfig.CONN)
    val es = EventSubscriber(client)

    val listener : (String, String) -> Unit = { event, key ->
        println("Event: $event, Key: $key")
    }
    println("Subscribe to keyspace events...")
    es.subscribe(listener)
    
    // Give some time for subscription to be established
    Thread.sleep(1000)
    
    client.connect().use { conn ->
        val cmds = conn.sync()
        
        println("Setting key with expiry...")
        cmds.setex("foo", 2, "foo-value")
        
        println("Setting another key...")
        cmds.set("bar", "bar-value")
        
        println("Deleting a key...")
        cmds.del("bar")
    }

    println("Waiting for events (30 seconds)...")
    Thread.sleep(5000)
    es.unsubscribe()
    es.close()
}

class EventSubscriber(val client: RedisClient){
    private val pattern = "__keyevent@0__:*"
    private val pubSubConn: StatefulRedisPubSubConnection<String,String> by lazy{
        client.connectPubSub()
    }

    fun subscribe(listener:(event: String, key: String)-> Unit){        
        pubSubConn.addListener(object : RedisPubSubListener<String, String> {
            override fun message(channel: String, message: String) {
                // This won't be called for pattern subscriptions
                listener(channel, message)
            }
            override fun message(pattern: String, channel: String, message: String) {
                // Extract event type from channel: __keyevent@0__:expired -> expired
                val eventType = channel.substringAfterLast(":")
                listener(eventType, message)
            }
            override fun subscribed(channel: String, count: Long) {}
            override fun psubscribed(pattern: String, count: Long) {
                println("Subscribed to pattern: $pattern")
            }
            override fun unsubscribed(channel: String, count: Long) {}
            override fun punsubscribed(pattern: String, count: Long) {}
        })
        pubSubConn.sync().psubscribe(pattern)
    }

    fun unsubscribe(){
        pubSubConn.sync().punsubscribe(pattern)
    }

    fun close() {
        if (pubSubConn.isOpen) pubSubConn.close()
    }
}