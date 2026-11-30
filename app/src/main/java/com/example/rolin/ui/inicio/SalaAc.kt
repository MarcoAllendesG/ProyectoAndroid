package com.example.rolin

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.example.rolin.ui.inicio.LoginAc
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.random.Random
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * Pantalla intermedia en la que el usuario crea sesión como dungeon master
 * o se une a una sala a través de un código usando Cloud Firestore.
 *
 * @author MarcoAllendesG
 */
class SalaAc : AppCompatActivity() {

    private lateinit var tvWelcome: TextView
    private lateinit var etCode: EditText
    private lateinit var btnCreate: Button
    private lateinit var btnJoin: Button

    // Instancia de Cloud Firestore (reemplaza a DatabaseHelper)
    private lateinit var db: FirebaseFirestore
    private var userEmail: String = "Aventurero"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sala)

        // Inicializamos Firestore
        db = FirebaseFirestore.getInstance()

        tvWelcome = findViewById(R.id.textView)
        etCode = findViewById(R.id.textView2)
        btnCreate = findViewById(R.id.btnCreate)
        btnJoin = findViewById(R.id.btnJoin)

        userEmail = intent.getStringExtra("USER_EMAIL") ?: "Aventurero"
        tvWelcome.text = "Bienvenido\n$userEmail"

        setupListeners()
        setupBackButton()
    }

    /**
     * Configura los eventos de clic para crear una sala en Firestore como DM
     * o verificar si existe en la nube para unirse como jugador.
     */
    private fun setupListeners() {
        btnCreate.setOnClickListener {
            // Desactivamos el botón brevemente para evitar dobles clics mientras responde la nube
            btnCreate.isEnabled = false

            val randomNum = Random.nextInt(1000, 9999)
            val generatedCode = "CAMP-$randomNum"

            // Estructura de la sala en Firestore
            val nuevaSala = hashMapOf(
                "codigo" to generatedCode,
                "dmEmail" to userEmail,
                "activa" to true,
                "fechaCreacion" to FieldValue.serverTimestamp()
            )

            db.collection("salas").document(generatedCode)
                .set(nuevaSala)
                .addOnSuccessListener {
                    btnCreate.isEnabled = true
                    Toast.makeText(this, "Sala creada: $generatedCode", Toast.LENGTH_SHORT).show()

                    val intent = Intent(this, DmAc::class.java).apply {
                        putExtra("SESSION_CODE", generatedCode)
                        putExtra("USER_EMAIL", userEmail)
                    }
                    startActivity(intent)
                }
                .addOnFailureListener { e ->
                    btnCreate.isEnabled = true
                    Toast.makeText(this, "Error al crear la sala: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        btnJoin.setOnClickListener {
            val inputCode = etCode.text.toString().trim().uppercase()

            if (inputCode.isEmpty()) {
                Toast.makeText(this, "Por favor ingrese un código válido", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnJoin.isEnabled = false

            // Consultamos en Firestore si el documento con ese código existe
            val salaRef = db.collection("salas").document(inputCode)
            salaRef.get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        // Registramos al jugador dentro de la subcolección de la sala
                        // (Solo vinculamos su correo, NO su hoja de personaje)
                        val jugadorEnSala = hashMapOf(
                            "email" to userEmail,
                            "conectado" to true,
                            "horaUnion" to FieldValue.serverTimestamp()
                        )

                        salaRef.collection("jugadores").document(userEmail)
                            .set(jugadorEnSala)
                            .addOnSuccessListener {
                                btnJoin.isEnabled = true
                                Toast.makeText(this, "Uniéndose a $inputCode...", Toast.LENGTH_SHORT).show()

                                val intent = Intent(this, JugadorAc::class.java).apply {
                                    putExtra("SESSION_CODE", inputCode)
                                    putExtra("USER_EMAIL", userEmail)
                                }
                                startActivity(intent)
                            }
                            .addOnFailureListener { e ->
                                btnJoin.isEnabled = true
                                Toast.makeText(this, "Error al registrar jugador: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                    } else {
                        btnJoin.isEnabled = true
                        Toast.makeText(this, "Código inválido o la sesión no existe", Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    btnJoin.isEnabled = true
                    Toast.makeText(this, "Error de conexión: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    /**
     * Intercepta el botón Atrás para regresar a la pantalla de inicio de sesión
     * limpiando la sesión actual sin cerrar la aplicación.
     */
    private fun setupBackButton() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                cerrarSesionYVolverALogin()
            }
        })
    }

    private fun cerrarSesionYVolverALogin() {
        // 1. Cerramos sesión en Firebase Authentication
        FirebaseAuth.getInstance().signOut()

        // 2. Limpiamos la credencial activa de Google (Credential Manager)
        val credentialManager = CredentialManager.create(this)
        lifecycleScope.launch {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                // Si el usuario inició con correo y contraseña, simplemente ignoramos
            } finally {
                // 3. Redirigimos al Login limpiando el historial de pantallas
                val intent = Intent(this@SalaAc, LoginAc::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
        }
    }
}