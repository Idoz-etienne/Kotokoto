package app.kotokoto.dictation

class FakeVault(var key: String? = null) : KeyVault {
    override fun read() = key
    override fun write(key: String?) {
        this.key = key
    }
}
