
import io.lettuce.core.RedisClient
import com.example.shared.RedisConfig
import com.example.shared.RedisHelper

val dbResult = "User(id=1, name=Alice)"

fun main(){
    println(getUserV3())
}

fun getUserV3(): String{
    return RedisHelper.withRedis { cmds ->
        val res = cmds.get("user:1")
        if (res != null) {
            println("Cache hit")
            res
        } else {
            cmds.setex("user:1", 60, dbResult)
            dbResult
        }
    }
}

fun getUserV2(): String{    
    return RedisClient.create(RedisConfig.CONN).use{client->
        client.connect().use{conn->
            val cmds = conn.sync()
            var res = cmds.get("user:1")
            if(res != null){
                println("Cached hit")
                res
            }else{
                println("Cached miss")
                cmds.setex("user:1",60, dbResult)
                dbResult
            }
        }
    }
}

fun getUser(): String{
    
    val client = RedisClient.create(RedisConfig.CONN)
    val conn = client.connect()
    val cmds = conn.sync()

    var res = cmds.get("user:1")
    if(res != null){
        println("Cached hit")
    }else{
        res = dbResult
        cmds.setex("user:1",60, res)
    }

    conn.close()
    client.shutdown()

    return res;
}

