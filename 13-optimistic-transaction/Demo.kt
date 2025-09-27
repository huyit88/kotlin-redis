import io.lettuce.core.api.sync.RedisCommands
import com.example.shared.RedisHelper

fun main(){
    RedisHelper.withRedis(){cmds->
        cmds.flushall()
        val acs = AcountService(cmds)
        val printRes = {println("u1: ${acs.balance("u1")} - u2: ${acs.balance("u2")} ")}

        acs.deposit("u1", 200)
        acs.deposit("u2", 300)
        printRes()

        acs.transfer("u1", "u2", 100, 2)
        printRes()
        
    }
}

class AcountService(val cmds: RedisCommands<String, String>){
    private fun accountKey(userId: String) = "account:$userId"

    fun deposit(userId: String, amount: Int){
        require(amount >= 0) { "amount must be >= 0" }
        val ak = accountKey(userId)        
        cmds.incrby(ak, amount.toLong())
    }

    fun balance(userId: String): Int{
        return cmds.get(accountKey(userId))?.toIntOrNull() ?: 0
    }

    fun transfer(from: String, to: String, amount: Int, maxRetries: Int): Boolean{        
        require(amount >= 0){ "amount must be >= 0" }

        val fromKey = accountKey(from)
        val toKey = accountKey(to)
        repeat(maxRetries){
            cmds.watch(fromKey, toKey)
            val fromBalance = cmds.get(fromKey)?.toIntOrNull() ?: 0
            if(fromBalance < amount){
                cmds.unwatch()
                return false
            }

            cmds.multi()
            cmds.decrby(accountKey(from), amount.toLong())
            cmds.incrby(accountKey(to), amount.toLong())
            val execRes = cmds.exec()
            if (execRes != null && !execRes.wasDiscarded()) {
                return true
            }        
        }    
        return false    
    }
}