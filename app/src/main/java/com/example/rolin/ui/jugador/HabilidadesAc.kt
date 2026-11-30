package com.example.rolin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Actividad dedicada a la creación, modificación o consulta de las habilidades
 * almacenadas en Cloud Firestore bajo el perfil del personaje (desacoplada de la sala).
 */
class HabilidadesAc : AppCompatActivity() {

    private lateinit var etTitulo1: EditText
    private lateinit var etTitulo2: EditText
    private lateinit var etDescripcion: EditText
    private lateinit var btnGuardar: Button
    private lateinit var btnActualizar: Button
    private lateinit var recyclerView: RecyclerView

    private val listaItems = mutableListOf<ItemData>()
    // Lista paralela para rastrear el ID de cada documento en Firestore
    private val listaDocIds = mutableListOf<String>()
    private lateinit var adapter: ItemAdapter
    private var posModificando: Int? = null

    private lateinit var db: FirebaseFirestore
    private var userEmail: String = ""
    private var sessionCode: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_habilidades)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top + 48, systemBars.right, systemBars.bottom)
            insets
        }

        db = FirebaseFirestore.getInstance()
        userEmail = intent.getStringExtra("USER_EMAIL") ?: ""
        sessionCode = intent.getStringExtra("SESSION_CODE") ?: ""

        etTitulo1 = findViewById(R.id.etNombreHabilidad)
        etTitulo2 = findViewById(R.id.etCosteHabilidad)
        etDescripcion = findViewById(R.id.etDescripcion)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnActualizar = findViewById(R.id.btnActualizar)
        recyclerView = findViewById(R.id.recyclerView)

        adapter = ItemAdapter(
            lista = listaItems,
            onEditClick = { item, position ->
                etTitulo1.setText(item.NombreHabilidad)
                etTitulo2.setText(item.CosteHabilidad)
                etDescripcion.setText(item.Descripcion)
                posModificando = position
            },
            onDeleteClick = { position ->
                eliminarHabilidadDeFirestore(position)
            }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // Escucha las habilidades del usuario en tiempo real
        escucharHabilidades()

        btnGuardar.setOnClickListener {
            val t1 = etTitulo1.text.toString().trim()
            val t2 = etTitulo2.text.toString().trim()
            val desc = etDescripcion.text.toString().trim()

            if (t1.isNotEmpty() && t2.isNotEmpty() && desc.isNotEmpty()) {
                crearHabilidadEnFirestore(t1, t2, desc)
            } else {
                Toast.makeText(this, "Completa todos los campos de la habilidad", Toast.LENGTH_SHORT).show()
            }
        }

        btnActualizar.setOnClickListener {
            posModificando?.let { pos ->
                val t1 = etTitulo1.text.toString().trim()
                val t2 = etTitulo2.text.toString().trim()
                val desc = etDescripcion.text.toString().trim()

                if (t1.isNotEmpty() && t2.isNotEmpty() && desc.isNotEmpty()) {
                    actualizarHabilidadEnFirestore(pos, t1, t2, desc)
                } else {
                    Toast.makeText(this, "Completa todos los campos para modificar", Toast.LENGTH_SHORT).show()
                }
            } ?: Toast.makeText(this, "Selecciona una habilidad de la lista primero", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Escucha en tiempo real las habilidades almacenadas en:
     * personajes/{userEmail}/habilidades
     */
    private fun escucharHabilidades() {
        if (userEmail.isBlank()) return

        db.collection("personajes").document(userEmail)
            .collection("habilidades")
            .addSnapshotListener { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener

                listaItems.clear()
                listaDocIds.clear()

                for (doc in snapshots.documents) {
                    val nombre = doc.getString("nombre") ?: ""
                    val coste = doc.getString("coste") ?: ""
                    val desc = doc.getString("descripcion") ?: ""

                    listaItems.add(
                        ItemData(
                            NombreHabilidad = nombre,
                            CosteHabilidad = coste,
                            Descripcion = desc
                        )
                    )
                    listaDocIds.add(doc.id)
                }
                adapter.notifyDataSetChanged()
            }
    }

    /**
     * Crea un nuevo documento de habilidad en Firestore.
     */
    private fun crearHabilidadEnFirestore(nombre: String, coste: String, desc: String) {
        if (userEmail.isBlank()) return
        btnGuardar.isEnabled = false

        val nuevaHabilidad = hashMapOf(
            "nombre" to nombre,
            "coste" to coste,
            "descripcion" to desc
        )

        db.collection("personajes").document(userEmail)
            .collection("habilidades")
            .add(nuevaHabilidad)
            .addOnSuccessListener {
                btnGuardar.isEnabled = true
                limpiarCampos()
                posModificando = null
                Toast.makeText(this, "Habilidad guardada", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                btnGuardar.isEnabled = true
                Toast.makeText(this, "Error al guardar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * Modifica el documento seleccionado en Firestore usando su ID almacenado.
     */
    private fun actualizarHabilidadEnFirestore(pos: Int, nombre: String, coste: String, desc: String) {
        if (userEmail.isBlank() || pos !in listaDocIds.indices) return
        val docId = listaDocIds[pos]
        btnActualizar.isEnabled = false

        val datosActualizados = mapOf(
            "nombre" to nombre,
            "coste" to coste,
            "descripcion" to desc
        )

        db.collection("personajes").document(userEmail)
            .collection("habilidades").document(docId)
            .update(datosActualizados)
            .addOnSuccessListener {
                btnActualizar.isEnabled = true
                limpiarCampos()
                posModificando = null
                Toast.makeText(this, "Habilidad modificada", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                btnActualizar.isEnabled = true
                Toast.makeText(this, "Error al modificar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * Elimina la habilidad de Firestore cuando se presiona el botón de borrar en el item.
     */
    private fun eliminarHabilidadDeFirestore(pos: Int) {
        if (userEmail.isBlank() || pos !in listaDocIds.indices) return
        val docId = listaDocIds[pos]

        db.collection("personajes").document(userEmail)
            .collection("habilidades").document(docId)
            .delete()
            .addOnSuccessListener {
                if (posModificando == pos) {
                    limpiarCampos()
                    posModificando = null
                }
                Toast.makeText(this, "Habilidad eliminada", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al eliminar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun limpiarCampos() {
        etTitulo1.text.clear()
        etTitulo2.text.clear()
        etDescripcion.text.clear()
    }
}