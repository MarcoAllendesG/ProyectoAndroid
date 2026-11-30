package com.example.rolin

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.rolin.databinding.ActivityInventarioBinding
import com.example.rolin.databinding.DialogObjetoBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID

/**
 * Pantalla encargada de administrar el inventario del personaje mediante un RecyclerView.
 * Permite crear, editar, eliminar y persistir objetos en Cloud Firestore bajo el perfil del usuario.
 */
class InventarioAc : AppCompatActivity() {

    private lateinit var binding: ActivityInventarioBinding
    private val listaObjetos = mutableListOf<ObjetoItem>()
    private lateinit var adapter: ObjetoAdapter

    private lateinit var db: FirebaseFirestore
    private var userEmail: String = ""
    private var sessionCode: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityInventarioBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        db = FirebaseFirestore.getInstance()
        userEmail = intent.getStringExtra("USER_EMAIL") ?: ""
        sessionCode = intent.getStringExtra("SESSION_CODE") ?: ""

        adapter = ObjetoAdapter(
            listaObjetos,
            onEditarClick = { itemAEditar ->
                mostrarDialogoFormulario(itemAEditar)
            },
            onEliminarClick = { itemAEliminar, posicion ->
                mostrarDialogoConfirmarEliminar(itemAEliminar, posicion)
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        // Escucha los objetos del personaje en tiempo real
        escucharInventario()

        binding.btnAgregar.setOnClickListener {
            mostrarDialogoFormulario(null)
        }
    }

    /**
     * Escucha en tiempo real los objetos almacenados en:
     * personajes/{userEmail}/inventario
     */
    private fun escucharInventario() {
        if (userEmail.isBlank()) return

        db.collection("personajes").document(userEmail)
            .collection("inventario")
            .addSnapshotListener { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener

                listaObjetos.clear()
                for (doc in snapshots.documents) {
                    val id = doc.getString("id") ?: doc.id
                    val nombre = doc.getString("nombre") ?: ""
                    val cantidad = doc.getLong("cantidad")?.toInt() ?: 1
                    listaObjetos.add(ObjetoItem(id, nombre, cantidad))
                }
                adapter.notifyDataSetChanged()
            }
    }

    /**
     * Guarda o actualiza un objeto directamente en Firestore usando su UUID como ID de documento.
     */
    private fun guardarObjetoEnFirestore(item: ObjetoItem, esEdicion: Boolean) {
        if (userEmail.isBlank()) return

        val datosObjeto = hashMapOf(
            "id" to item.id,
            "nombre" to item.nombre,
            "cantidad" to item.cantidad
        )

        db.collection("personajes").document(userEmail)
            .collection("inventario").document(item.id)
            .set(datosObjeto)
            .addOnSuccessListener {
                val mensaje = if (esEdicion) "Objeto modificado" else "Objeto agregado"
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al guardar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * Elimina el objeto seleccionado de Firestore.
     */
    private fun eliminarObjetoDeFirestore(item: ObjetoItem) {
        if (userEmail.isBlank()) return

        db.collection("personajes").document(userEmail)
            .collection("inventario").document(item.id)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "${item.nombre} eliminado", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al eliminar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    /**
     * Muestra un cuadro de diálogo para registrar un nuevo objeto o modificar uno ya existente.
     *
     * @param item Objeto a editar o crear.
     */
    private fun mostrarDialogoFormulario(item: ObjetoItem?) {
        val dialogBinding = DialogObjetoBinding.inflate(LayoutInflater.from(this))
        val builder = AlertDialog.Builder(this)
        builder.setView(dialogBinding.root)

        if (item != null) {
            builder.setTitle("Modificar Objeto")
            dialogBinding.etNombre.setText(item.nombre)
            dialogBinding.etCantidad.setText(item.cantidad.toString())
        } else {
            builder.setTitle("Agregar Nuevo Objeto")
        }

        builder.setPositiveButton("Guardar") { dialog, _ ->
            val nombre = dialogBinding.etNombre.text.toString().trim()
            val cantidadStr = dialogBinding.etCantidad.text.toString().trim()

            if (nombre.isEmpty() || cantidadStr.isEmpty()) {
                Toast.makeText(this, "Por favor, llena todos los campos", Toast.LENGTH_SHORT).show()
            } else {
                val cantidad = cantidadStr.toIntOrNull() ?: 1

                if (item != null) {
                    item.nombre = nombre
                    item.cantidad = cantidad
                    guardarObjetoEnFirestore(item, esEdicion = true)
                } else {
                    val nuevoItem = ObjetoItem(UUID.randomUUID().toString(), nombre, cantidad)
                    guardarObjetoEnFirestore(nuevoItem, esEdicion = false)
                }
                dialog.dismiss()
            }
        }

        builder.setNegativeButton("Cancelar") { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    /**
     * Muestra una alerta de confirmación antes de remover un objeto del inventario.
     *
     * @param item Elemento seleccionado para eliminar.
     * @param posicion Índice del elemento dentro de la lista del adaptador.
     */
    private fun mostrarDialogoConfirmarEliminar(item: ObjetoItem, posicion: Int) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar objeto")
            .setMessage("¿Estás seguro de que deseas eliminar '${item.nombre}' del inventario?")
            .setPositiveButton("Eliminar") { dialog, _ ->
                eliminarObjetoDeFirestore(item)
                dialog.dismiss()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
    }
}