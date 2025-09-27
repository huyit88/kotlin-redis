import io.lettuce.core.api.sync.RedisCommands
import com.example.shared.RedisHelper

fun main(){
    RedisHelper.withRedis(){cmds->
        val tagService = TagService(cmds)

        tagService.addTags("1", setOf("kotlin", "redis", "k8s"))
        tagService.addTags("2", setOf("kotlin", "redis", "k8s"))

        println(tagService.getTags("1"))

        tagService.removeTags("1", setOf("k8s"))

        println(tagService.getTags("1"))
        
        println(tagService.similarUsers("1", 1, setOf("2")))
    }
}

class TagService(private val cmds: RedisCommands<String, String>){
    
    fun addTags(userId: String, tags: Set<String>){
        cmds.sadd("user:$userId:tags", *tags.toTypedArray())
    }

    fun removeTags(userId: String, tags: Set<String>){
        cmds.srem("user:$userId:tags", *tags.toTypedArray())
    }

    fun getTags(userId: String): Set<String>{
        return cmds.smembers("user:$userId:tags")
    }

    fun similarUsers(userId: String, topK: Int, candidateUserIds: Set<String>): List<Pair<String, Double>>{
        val res = mutableListOf<Pair<String, Double>>()
        val userTagKey = "user:$userId:tags"
        val tagSize = cmds.scard(userTagKey)
        for(cUserId in candidateUserIds){
            val cTagKey = "user:$cUserId:tags"
            val cTagSize = cmds.scard(cTagKey)
            val inter = cmds.sintercard(2, userTagKey, cTagKey)
            val union = cTagSize + tagSize - inter
            val sim = if (union == 0L) 0.0 else inter.toDouble() / union.toDouble()
            res.add(cUserId to sim)
        }
        return res.sortedByDescending{it.second}.take(topK)
    }
}
