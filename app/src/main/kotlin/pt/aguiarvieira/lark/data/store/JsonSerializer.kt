package pt.aguiarvieira.lark.data.store

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import pt.aguiarvieira.lark.data.api.LarkJson
import java.io.InputStream
import java.io.OutputStream

class JsonSerializer<T>(override val defaultValue: T, private val serializer: KSerializer<T>) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        LarkJson.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Can't read stored data", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(LarkJson.encodeToString(serializer, t).encodeToByteArray())
    }
}
