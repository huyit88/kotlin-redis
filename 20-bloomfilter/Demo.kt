import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import kotlin.random.Random
import java.security.MessageDigest
import java.nio.ByteBuffer

fun main(){
    RedisHelper.withRedis(){cmds->
        val bf = BloomFilterV2(cmds, 1000, 3)
        bf.add("bf:users", "alice")
        bf.add("bf:users", "bob")

        val res1 = bf.mightContain("bf:users", "alice")
        val res2 = bf.mightContain("bf:users", "bob")
        val res3 = bf.mightContain("bf:users", "robert")

        println("alice:${res1} bob:${res2} robert:${res3}")
    }
}

class BloomFilter(
    val cmds: RedisCommands<String, String>, 
    val bitMapSize: Int, 
    val qtyHashFunc: Int){
    private val hashFuncs: List<(String) -> Int>

    init {
        hashFuncs = (1..qtyHashFunc).map{ seed->
            val randomFactor = Random(seed).nextInt()
            fun(value: String): Int {
                return Math.floorMod(value.hashCode() * randomFactor, bitMapSize).toInt()
            }
        }
    }

    fun add(key: String, value: String){
        val listHashCodes = hashFuncs.map{hf -> hf(value)}
        listHashCodes.forEach{
            cmds.setbit(key, it.toLong(), 1)
        }
    }

    fun mightContain(key: String, value: String): Boolean {
        val listHashCodes = hashFuncs.map{hf -> hf(value)}
        return listHashCodes.all{
            cmds.getbit(key, it.toLong()) == 1L
        }
    }
}

class BloomFilterV2(
    private val cmds: RedisCommands<String, String>,
    private val bitMapSize: Int,      // m
    private val numHashes: Int        // k
) {
    private fun sha256H1H2(value: String): Pair<Int, Int> {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        val buf = ByteBuffer.wrap(digest)
        val h1 = buf.int
        val h2 = buf.int
        return h1 to h2
    }

    private fun positions(value: String): IntArray {
        val (h1, h2) = sha256H1H2(value)
        val pos = IntArray(numHashes)
        for (i in 0 until numHashes) {
            // h_i = (h1 + i*h2) mod m  (double hashing)
            val hi = h1 + i * h2
            pos[i] = Math.floorMod(hi, bitMapSize)
        }
        return pos
    }

    fun add(key: String, value: String) {
        val pos = positions(value)
        for (p in pos) {
            cmds.setbit(key, p.toLong(), 1)
        }
    }

    fun mightContain(key: String, value: String): Boolean {
        val pos = positions(value)
        for (p in pos) {
            if (cmds.getbit(key, p.toLong()) == 0L) return false
        }
        return true
    }
}