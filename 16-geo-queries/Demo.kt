import com.example.shared.RedisHelper
import io.lettuce.core.api.sync.RedisCommands
import io.lettuce.core.GeoArgs

fun main(){
    RedisHelper.withRedis(){cmds->
        val sl = StoreLocator(cmds)
        sl.addLocation("store1", -122.4194, 37.7749) // San Francisco
        sl.addLocation("store2", -118.2437, 34.0522) // Los Angeles
        sl.addLocation("store3",  -74.0060, 40.7128) // New York

        val distance = sl.distance("store1","store2") // ~559 km.
        println("distance between store1 and store2 $distance")

        val nearBys = sl.nearby(-122.42, 37.77, 600.0, 2) // → finds SF and LA (within 600 km).
        nearBys.forEach{it -> println("${it.id}: ${it.dist}")}
    }
}

class Location(val id: String, 
val lat: Double,
val lon: Double, 
val dist: Double? = null)

class StoreLocator(val cmds: RedisCommands<String, String>){
    private val key = "sl:location"

    fun addLocation(id: String, lon: Double, lat: Double): Long{
        return cmds.geoadd(key, lon, lat, id)
    }

    fun distance(id1: String, id2: String): Double{
        return cmds.geodist(key, id1, id2, GeoArgs.Unit.km) ?: Double.NaN
    }

    fun nearby(lon: Double, lat: Double, radiusKm: Double, limit: Int): List<Location>{
        val args = GeoArgs().withCoordinates().withDistance().asc().withCount(limit.toLong())
        val results = cmds.georadius(key, lon, lat, radiusKm, GeoArgs.Unit.km, args)
        return results.map{ gw ->
            val coord = gw.coordinates
            val dist = gw.distance
            Location(
                gw.member, coord.x.toDouble(), coord.y.toDouble(), dist.toDouble() )
            }
    }
}