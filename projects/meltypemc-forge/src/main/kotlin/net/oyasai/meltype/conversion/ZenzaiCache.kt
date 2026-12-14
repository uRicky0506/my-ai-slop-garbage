package net.oyasai.meltype.conversion

class ZenzaiCache(private val capacity: Int = 256) {
    private val values = LinkedHashMap<String, String>(capacity, 0.75f, true)

    @Synchronized operator fun get(key: String) = values[key]

    @Synchronized operator fun set(key: String, value: String) {
        values[key] = value
        if (values.size > capacity) values.remove(values.keys.first())
    }
}
