package com.example.rolin

import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Representa la entidad de un enemigo o monstruo dentro del registro de combate.
 */
data class EnemyEntity(
    val id: String = "",
    val name: String = "",
    val maxHp: Int = 1,
    var currentHp: Int = 1,
    val imageUri: String? = null
)

/**
 * Representa el resumen en vivo de un jugador conectado a la sala actual.
 */
data class PlayerSummary(
    val email: String = "",
    val nombre: String = "Sin nombre",
    val raza: String = "",
    val clase: String = "",
    val nivel: String = "1",
    val vidaActual: String = "0",
    val vidaMax: String = "0",
    val manaActual: String = "0",
    val manaMax: String = "0"
)

/**
 * ViewModel compartido entre los fragmentos del Dungeon Master.
 * Sincroniza en tiempo real enemigos y fichas de jugadores desde Cloud Firestore.
 */
class DungeonMasterViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()

    private val _enemies = MutableStateFlow<List<EnemyEntity>>(emptyList())
    val enemies: StateFlow<List<EnemyEntity>> = _enemies

    private val _players = MutableStateFlow<List<PlayerSummary>>(emptyList())
    val players: StateFlow<List<PlayerSummary>> = _players

    var campaignCode: String = ""
    var dmEmail: String = ""

    private var enemiesListener: ListenerRegistration? = null
    private var roomPlayersListener: ListenerRegistration? = null
    private val playerProfileListeners = mutableMapOf<String, ListenerRegistration>()
    private val playersMap = mutableMapOf<String, PlayerSummary>()

    /**
     * Inicia la escucha en tiempo real de enemigos y jugadores para la sala indicada.
     */
    fun iniciarSincronizacionSala(code: String) {
        if (code.isBlank() || (campaignCode == code && enemiesListener != null)) return
        campaignCode = code

        escucharEnemigos()
        escucharJugadoresEnSala()
    }

    /**
     * Escucha cambios en tiempo real en: salas/{campaignCode}/enemigos
     */
    private fun escucharEnemigos() {
        enemiesListener?.remove()
        enemiesListener = db.collection("salas").document(campaignCode)
            .collection("enemigos")
            .addSnapshotListener { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener

                val lista = snapshots.documents.map { doc ->
                    EnemyEntity(
                        id = doc.getString("id") ?: doc.id,
                        name = doc.getString("name") ?: "Enemigo",
                        maxHp = doc.getLong("maxHp")?.toInt() ?: 1,
                        currentHp = doc.getLong("currentHp")?.toInt() ?: 1,
                        imageUri = doc.getString("imageUri")
                    )
                }
                _enemies.value = lista
            }
    }

    /**
     * Escucha qué jugadores se unen a salas/{campaignCode}/jugadores y enlaza
     * un listener en vivo a personajes/{email} para ver sus estadísticas en tiempo real.
     */
    private fun escucharJugadoresEnSala() {
        roomPlayersListener?.remove()
        roomPlayersListener = db.collection("salas").document(campaignCode)
            .collection("jugadores")
            .addSnapshotListener { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener

                val emailsActivos = snapshots.documents.map { it.id }.toSet()

                // Eliminar listeners de jugadores que hayan salido
                val toRemove = playerProfileListeners.keys.filter { it !in emailsActivos }
                for (email in toRemove) {
                    playerProfileListeners[email]?.remove()
                    playerProfileListeners.remove(email)
                    playersMap.remove(email)
                }
                _players.value = playersMap.values.toList()

                // Suscribirse a la ficha desacoplada de cada jugador conectado
                for (email in emailsActivos) {
                    if (!playerProfileListeners.containsKey(email)) {
                        val listener = db.collection("personajes").document(email)
                            .addSnapshotListener { doc, _ ->
                                val resumen = if (doc != null && doc.exists()) {
                                    PlayerSummary(
                                        email = email,
                                        nombre = doc.getString("nombre")?.ifBlank { email } ?: email,
                                        raza = doc.getString("raza") ?: "",
                                        clase = doc.getString("clase") ?: "",
                                        nivel = doc.getString("nivel") ?: "1",
                                        vidaActual = doc.getString("vidaActual") ?: "0",
                                        vidaMax = doc.getString("vidaMax") ?: "0",
                                        manaActual = doc.getString("manaActual") ?: "0",
                                        manaMax = doc.getString("manaMax") ?: "0"
                                    )
                                } else {
                                    PlayerSummary(email = email, nombre = email)
                                }
                                playersMap[email] = resumen
                                _players.value = playersMap.values.toList()
                            }
                        playerProfileListeners[email] = listener
                    }
                }
            }
    }

    /**
     * Crea y guarda un nuevo enemigo directamente en Firestore.
     */
    fun addEnemy(name: String, maxHp: Int, imageUri: String? = null) {
        if (campaignCode.isBlank()) return
        val id = System.currentTimeMillis().toString()
        val enemyData = hashMapOf(
            "id" to id,
            "name" to name,
            "maxHp" to maxHp,
            "currentHp" to maxHp,
            "imageUri" to imageUri
        )

        db.collection("salas").document(campaignCode)
            .collection("enemigos").document(id)
            .set(enemyData)
    }

    /**
     * Actualiza la vida del enemigo en Firestore manteniendo el rango [0, maxHp].
     */
    fun updateEnemyHp(enemyId: String, delta: Int) {
        if (campaignCode.isBlank()) return
        val enemy = _enemies.value.find { it.id == enemyId } ?: return
        val newHp = (enemy.currentHp + delta).coerceIn(0, enemy.maxHp)

        db.collection("salas").document(campaignCode)
            .collection("enemigos").document(enemyId)
            .update("currentHp", newHp)
    }

    /**
     * Elimina el enemigo de Firestore.
     */
    fun removeEnemy(enemyId: String) {
        if (campaignCode.isBlank()) return
        db.collection("salas").document(campaignCode)
            .collection("enemigos").document(enemyId)
            .delete()
    }

    override fun onCleared() {
        super.onCleared()
        enemiesListener?.remove()
        roomPlayersListener?.remove()
        playerProfileListeners.values.forEach { it.remove() }
    }
}