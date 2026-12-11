package bg.anastasov.gotvarnik.data
data class ShopState(val selection: Map<String, Int> = emptyMap(), val checked: Set<String> = emptySet(), val extra: List<String> = emptyList())
class ImportException(message: String) : Exception(message)
