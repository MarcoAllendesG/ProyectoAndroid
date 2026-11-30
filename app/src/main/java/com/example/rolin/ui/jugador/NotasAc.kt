package com.example.rolin

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Bloc de notas rápido integrado para que el jugador registre pistas, eventos
 * o recordatorios de la sesión y los almacene en Cloud Firestore bajo su personaje.
 */
class NotasAc : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private var userEmail: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notas)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        db = FirebaseFirestore.getInstance()
        userEmail = intent.getStringExtra("USER_EMAIL") ?: ""

        val etNote = findViewById<EditText>(R.id.etNote)
        val btnSave = findViewById<Button>(R.id.btnSave)

        // Cargar las notas guardadas desde personajes/{userEmail}
        if (userEmail.isNotBlank()) {
            db.collection("personajes").document(userEmail)
                .get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        etNote.setText(doc.getString("notas") ?: "")
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error al cargar notas: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        btnSave.setOnClickListener {
            if (userEmail.isBlank()) {
                Toast.makeText(this, "Error: usuario no identificado", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            val notaTexto = etNote.text.toString()

            val datosNota = hashMapOf(
                "notas" to notaTexto
            )

            // SetOptions.merge() actualiza solo el campo 'notas' sin borrar la ficha
            db.collection("personajes").document(userEmail)
                .set(datosNota, SetOptions.merge())
                .addOnSuccessListener {
                    Toast.makeText(this, "Nota guardada", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    btnSave.isEnabled = true
                    Toast.makeText(this, "Error al guardar nota: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }
}