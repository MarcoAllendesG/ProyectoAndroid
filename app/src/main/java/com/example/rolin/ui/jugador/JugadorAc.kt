package com.example.rolin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream

/**
 * Actividad principal del rol Jugador que gestiona la ficha de personaje digital,
 * conectada a Cloud Firestore por usuario (desacoplada del código de sala).
 *
 * @author MarcoAllendesG
 */
class JugadorAc : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private var userEmail = ""
    private var sessionCode = ""
    private var avatarBase64: String? = null

    private lateinit var imgAvatarPersonaje: ImageView
    private lateinit var etNombre: EditText
    private lateinit var etRaza: EditText
    private lateinit var etClase: EditText
    private lateinit var etNivel: EditText
    private lateinit var etDados: EditText

    // Estadísticas
    private lateinit var etFuerza: EditText
    private lateinit var etInteligencia: EditText
    private lateinit var etBloqueo: EditText
    private lateinit var etContrataque: EditText
    private lateinit var etDestreza: EditText
    private lateinit var etSabiduria: EditText

    // Atributos
    private lateinit var etVoluntad: EditText
    private lateinit var etSigilo: EditText
    private lateinit var etIntimidacion: EditText
    private lateinit var etPercepcion: EditText
    private lateinit var etSuerte: EditText
    private lateinit var etCarisma: EditText

    // Estado y Barras
    private lateinit var etVidaActual: EditText
    private lateinit var etVidaMax: EditText
    private lateinit var etManaActual: EditText
    private lateinit var etManaMax: EditText
    private lateinit var etAguanteActual: EditText
    private lateinit var etAguanteMax: EditText
    private lateinit var pbVida: ProgressBar
    private lateinit var pbMana: ProgressBar
    private lateinit var pbAguante: ProgressBar

    private val tomarFotoLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        if (bitmap != null) {
            imgAvatarPersonaje.setImageBitmap(bitmap)
            avatarBase64 = bitmapToBase64(bitmap)
        } else {
            Toast.makeText(this, "Acción cancelada", Toast.LENGTH_SHORT).show()
        }
    }

    private val solicitarPermisoLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { esConcedido: Boolean ->
        if (esConcedido) {
            tomarFotoLauncher.launch(null)
        } else {
            Toast.makeText(this, "Permiso de cámara denegado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_jugador)

        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        db = FirebaseFirestore.getInstance()
        userEmail = intent.getStringExtra("USER_EMAIL") ?: ""
        sessionCode = intent.getStringExtra("SESSION_CODE") ?: ""

        enlazarVistas()

        vincularBarraYValidar(etVidaActual, etVidaMax, pbVida, "Vida")
        vincularBarraYValidar(etManaActual, etManaMax, pbMana, "Maná")
        vincularBarraYValidar(etAguanteActual, etAguanteMax, pbAguante, "Aguante")

        // Cargamos la ficha desde Firestore vinculada al correo del usuario
        cargarFichaPersonaje()

        configurarBotones()
    }

    private fun enlazarVistas() {
        imgAvatarPersonaje = findViewById(R.id.imgAvatarPersonaje)
        etNombre = findViewById(R.id.etNombre)
        etRaza = findViewById(R.id.etRaza)
        etClase = findViewById(R.id.etClase)
        etNivel = findViewById(R.id.etNivel)
        etDados = findViewById(R.id.etDados)

        etFuerza = findViewById(R.id.etFuerza)
        etInteligencia = findViewById(R.id.etInteligencia)
        etBloqueo = findViewById(R.id.etBloqueo)
        etContrataque = findViewById(R.id.etContrataque)
        etDestreza = findViewById(R.id.etDestreza)
        etSabiduria = findViewById(R.id.etSabiduría)

        etVoluntad = findViewById(R.id.etVoluntad)
        etSigilo = findViewById(R.id.etSigilo)
        etIntimidacion = findViewById(R.id.etIntimidacion)
        etPercepcion = findViewById(R.id.etPercepcion)
        etSuerte = findViewById(R.id.etSuerte)
        etCarisma = findViewById(R.id.etCarisma)

        etVidaActual = findViewById(R.id.etVidaActual)
        etVidaMax = findViewById(R.id.etVidaMax)
        etManaActual = findViewById(R.id.etManaActual)
        etManaMax = findViewById(R.id.etManaMax)
        etAguanteActual = findViewById(R.id.etAguanteActual)
        etAguanteMax = findViewById(R.id.etAguanteMax)

        pbVida = findViewById(R.id.pbVida)
        pbMana = findViewById(R.id.pbMana)
        pbAguante = findViewById(R.id.pbAguante)
    }

    private fun configurarBotones() {
        val btnDados = findViewById<Button>(R.id.btnDados)
        val btnCalculadora = findViewById<Button>(R.id.btnCalculadora)
        val btnNotas = findViewById<Button>(R.id.btnNotas)
        val btnInventario = findViewById<Button>(R.id.btnInventario)
        val btnHabilidades = findViewById<Button>(R.id.btnHabilidades)

        imgAvatarPersonaje.setOnClickListener {
            verificarPermisoYTomarFoto()
        }

        btnHabilidades.setOnClickListener {
            val intent = Intent(this, HabilidadesAc::class.java).apply {
                putExtra("USER_EMAIL", userEmail)
                putExtra("SESSION_CODE", sessionCode)
            }
            startActivity(intent)
        }

        btnDados.setOnClickListener {
            startActivity(Intent(this, DadoAc::class.java))
        }

        btnInventario.setOnClickListener {
            val intent = Intent(this, InventarioAc::class.java).apply {
                putExtra("USER_EMAIL", userEmail)
                putExtra("SESSION_CODE", sessionCode)
            }
            startActivity(intent)
        }

        btnCalculadora.setOnClickListener {
            startActivity(Intent(this, CalculadoraAc::class.java))
        }

        btnNotas.setOnClickListener {
            val intent = Intent(this, NotasAc::class.java).apply {
                putExtra("USER_EMAIL", userEmail)
                putExtra("SESSION_CODE", sessionCode)
            }
            startActivity(intent)
        }
    }

    /**
     * Carga la hoja de personaje desde Firestore usando únicamente el userEmail.
     * De este modo, los datos persisten aunque el jugador entre a una sala con código nuevo.
     */
    private fun cargarFichaPersonaje() {
        if (userEmail.isBlank()) return

        db.collection("personajes").document(userEmail)
            .get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    etNombre.setText(doc.getString("nombre") ?: "")
                    etRaza.setText(doc.getString("raza") ?: "")
                    etClase.setText(doc.getString("clase") ?: "")
                    etNivel.setText(doc.getString("nivel") ?: "")
                    etDados.setText(doc.getString("dados") ?: "")

                    etFuerza.setText(doc.getString("fuerza") ?: "")
                    etInteligencia.setText(doc.getString("inteligencia") ?: "")
                    etBloqueo.setText(doc.getString("bloqueo") ?: "")
                    etContrataque.setText(doc.getString("contrataque") ?: "")
                    etDestreza.setText(doc.getString("destreza") ?: "")
                    etSabiduria.setText(doc.getString("sabiduria") ?: "")

                    etVoluntad.setText(doc.getString("voluntad") ?: "")
                    etSigilo.setText(doc.getString("sigilo") ?: "")
                    etIntimidacion.setText(doc.getString("intimidacion") ?: "")
                    etPercepcion.setText(doc.getString("percepcion") ?: "")
                    etSuerte.setText(doc.getString("suerte") ?: "")
                    etCarisma.setText(doc.getString("carisma") ?: "")

                    // Cargar máximos primero para que la validación de las barras funcione bien
                    etVidaMax.setText(doc.getString("vidaMax") ?: "")
                    etVidaActual.setText(doc.getString("vidaActual") ?: "")
                    etManaMax.setText(doc.getString("manaMax") ?: "")
                    etManaActual.setText(doc.getString("manaActual") ?: "")
                    etAguanteMax.setText(doc.getString("aguanteMax") ?: "")
                    etAguanteActual.setText(doc.getString("aguanteActual") ?: "")

                    val imgStr = doc.getString("avatarBase64")
                    if (!imgStr.isNullOrEmpty()) {
                        avatarBase64 = imgStr
                        val bmp = base64ToBitmap(imgStr)
                        if (bmp != null) imgAvatarPersonaje.setImageBitmap(bmp)
                    }
                }
            }
            .addOnFailureListener { e ->Toast.makeText(this, "Error al cargar ficha: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
    override fun onPause() {
        super.onPause()
        guardarFichaPersonaje()
    }
    /**
     * Guarda toda la información de la ficha en Cloud Firestore bajo el documento
     * del usuario (personajes/{userEmail}), manteniendo también referencia de la sala activa.
     */
    private fun guardarFichaPersonaje() {
        if (userEmail.isBlank()) return
        val ficha = hashMapOf(
            "userEmail" to userEmail,
            "ultimaSala" to sessionCode,
            "nombre" to etNombre.text.toString(),
            "raza" to etRaza.text.toString(),
            "clase" to etClase.text.toString(),
            "nivel" to etNivel.text.toString(),
            "dados" to etDados.text.toString(),
            "fuerza" to etFuerza.text.toString(),
            "inteligencia" to etInteligencia.text.toString(),
            "bloqueo" to etBloqueo.text.toString(),
            "contrataque" to etContrataque.text.toString(),
            "destreza" to etDestreza.text.toString(),
            "sabiduria" to etSabiduria.text.toString(),
            "voluntad" to etVoluntad.text.toString(),
            "sigilo" to etSigilo.text.toString(),
            "intimidacion" to etIntimidacion.text.toString(),
            "percepcion" to etPercepcion.text.toString(),
            "suerte" to etSuerte.text.toString(),
            "carisma" to etCarisma.text.toString(),
            "vidaActual" to etVidaActual.text.toString(),
            "vidaMax" to etVidaMax.text.toString(),
            "manaActual" to etManaActual.text.toString(),
            "manaMax" to etManaMax.text.toString(),
            "aguanteActual" to etAguanteActual.text.toString(),
            "aguanteMax" to etAguanteMax.text.toString(),
            "avatarBase64" to (avatarBase64 ?: "")
        )
        db.collection("personajes").document(userEmail)
            .set(ficha, SetOptions.merge())
    }
    private fun verificarPermisoYTomarFoto() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> {
                tomarFotoLauncher.launch(null)
            }
            else -> {
                solicitarPermisoLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    private fun vincularBarraYValidar(etActual: EditText, etMax: EditText, progressBar: ProgressBar, nombreAtributo: String) {
        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val actualStr = etActual.text.toString()
                val maxStr = etMax.text.toString()
                if (actualStr.isNotEmpty() && maxStr.isNotEmpty()) {
                    var actual = actualStr.toIntOrNull() ?: 0
                    val max = maxStr.toIntOrNull() ?: 1
                    if (actual > max) {
                        actual = max
                        etActual.setText(max.toString())
                        etActual.setSelection(etActual.text.length)
                        Toast.makeText(this@JugadorAc, "$nombreAtributo no puede superar el máximo", Toast.LENGTH_SHORT).show()
                    }
                    progressBar.max = max
                    progressBar.progress = actual
                } else {
                    progressBar.progress = 0
                }
            }
        }
        etActual.addTextChangedListener(textWatcher)
        etMax.addTextChangedListener(textWatcher)
    }
    private fun bitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
        val byteArray = stream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }
    private fun base64ToBitmap(base64Str: String): Bitmap? {
        return try {
            val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            null
        }
    }
}