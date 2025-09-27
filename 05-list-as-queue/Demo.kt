import com.example.shared.RedisHelper

const val QUEUE_NAME="taskQueue"

fun main() {
    (1..3).forEach { id ->
        Thread { worker(id) }.start()
    }

    push("Task A")
    push("Task B")
    push("Task C")
}

fun push(task: String){
    RedisHelper.withRedis(){ cmds ->
        cmds.rpush(QUEUE_NAME, task)
    }
}

fun pop(): String{
    return RedisHelper.withRedis(){cmds ->
        cmds.lpop(QUEUE_NAME)
    }
}

fun worker(workerId: Int){
    val task = RedisHelper.withRedis(){cmds->
        cmds.blpop(0, QUEUE_NAME)
    }
    println("Worker $workerId processing: ${task}")
}