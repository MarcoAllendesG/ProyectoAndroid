package com.example.rolin.ui.inicio;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.example.rolin.R;
import com.example.rolin.SalaAc;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executors;

/**
 * Actividad inicial de la aplicación encargada de gestionar el inicio de sesión
 * y el registro mediante Correo/Contraseña o Cuenta de Google con Firebase Authentication.
 *
 * @author MarcoAllendesG
 */
public class LoginAc extends AppCompatActivity {

    // REEMPLAZA ESTO CON TU WEB CLIENT ID DE FIREBASE CONSOLE
    private static final String WEB_CLIENT_ID = "369980013151-dc6vcsgg257de0b5btnte6p9jfmfq0cd.apps.googleusercontent.com";

    private EditText etEmail, etPassword;
    private Button btnLogin, btnRegister, btnGoogleSignIn;
    private FirebaseAuth mAuth;
    private CredentialManager credentialManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Inicializamos Firebase Authentication y Credential Manager
        mAuth = FirebaseAuth.getInstance();
        credentialManager = CredentialManager.create(this);

        // Vinculamos las vistas del XML
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);

        setupListeners();
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String email = etEmail.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (validateInputs(email, password)) {
                    setButtonsEnabled(false);

                    mAuth.signInWithEmailAndPassword(email, password)
                            .addOnCompleteListener(LoginAc.this, new OnCompleteListener<AuthResult>() {
                                @Override
                                public void onComplete(@NonNull Task<AuthResult> task) {
                                    setButtonsEnabled(true);
                                    if (task.isSuccessful()) {
                                        Toast.makeText(LoginAc.this, "¡Bienvenido a My DnD Pal!", Toast.LENGTH_SHORT).show();
                                        goToMainMenu(email);
                                    } else {
                                        Toast.makeText(LoginAc.this, "Correo o contraseña incorrectos", Toast.LENGTH_SHORT).show();
                                    }
                                }
                            });
                }
            }
        });

        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String email = etEmail.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (validateInputs(email, password)) {
                    setButtonsEnabled(false);

                    mAuth.createUserWithEmailAndPassword(email, password)
                            .addOnCompleteListener(LoginAc.this, new OnCompleteListener<AuthResult>() {
                                @Override
                                public void onComplete(@NonNull Task<AuthResult> task) {
                                    setButtonsEnabled(true);
                                    if (task.isSuccessful()) {
                                        Toast.makeText(LoginAc.this, "Usuario registrado con éxito", Toast.LENGTH_SHORT).show();
                                        goToMainMenu(email);
                                    } else {
                                        if (task.getException() instanceof FirebaseAuthUserCollisionException) {
                                            Toast.makeText(LoginAc.this, "Error: El correo ya está registrado", Toast.LENGTH_SHORT).show();
                                        } else {
                                            String errorMsg = task.getException() != null ? task.getException().getMessage() : "Error al registrar";
                                            Toast.makeText(LoginAc.this, "Error: " + errorMsg, Toast.LENGTH_LONG).show();
                                        }
                                    }
                                }
                            });
                }
            }
        });

        btnGoogleSignIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                iniciarSesionConGoogle();
            }
        });
    }

    /**
     * Despliega el selector de cuentas de Google del dispositivo mediante Credential Manager.
     */
    private void iniciarSesionConGoogle() {
        setButtonsEnabled(false);

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                Executors.newSingleThreadExecutor(),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential &&
                                credential.getType().equals(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)) {
                            GoogleIdTokenCredential googleIdTokenCredential =
                                    GoogleIdTokenCredential.createFrom(credential.getData());
                            autenticarEnFirebaseConGoogle(googleIdTokenCredential.getIdToken());
                        } else {
                            runOnUiThread(() -> {
                                setButtonsEnabled(true);
                                Toast.makeText(LoginAc.this, "Credencial de Google no válida", Toast.LENGTH_SHORT).show();
                            });
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        runOnUiThread(() -> {
                            setButtonsEnabled(true);
                            Toast.makeText(LoginAc.this, "Inicio cancelado o error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    }
                }
        );
    }

    /**
     * Intercambia el token de Google por una sesión activa dentro de Firebase Authentication.
     */
    private void autenticarEnFirebaseConGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    runOnUiThread(() -> {
                        setButtonsEnabled(true);
                        if (task.isSuccessful() && mAuth.getCurrentUser() != null) {
                            String email = mAuth.getCurrentUser().getEmail();
                            Toast.makeText(LoginAc.this, "¡Bienvenido " + email + "!", Toast.LENGTH_SHORT).show();
                            goToMainMenu(email != null ? email : "Aventurero");
                        } else {
                            Toast.makeText(LoginAc.this, "Error al autenticar con Firebase", Toast.LENGTH_SHORT).show();
                        }
                    });
                });
    }

    /**
     * Valida formato de correo y longitud mínima de contraseña exigida por Firebase (6 caracteres).
     */
    private boolean validateInputs(String email, String password) {
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Por favor completa todos los campos", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Ingresa un correo electrónico válido", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (password.length() < 6) {Toast.makeText(this, "La contraseña debe tener al menos 6 caracteres", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }
    private void setButtonsEnabled(boolean enabled) {
        btnLogin.setEnabled(enabled);
        btnRegister.setEnabled(enabled);
        btnGoogleSignIn.setEnabled(enabled);
    }
    /**
     * Redirige al usuario autenticado hacia la pantalla de selección de rol (SalaAc),
     * transfiriendo su correo electrónico mediante un Intent.
     */
    private void goToMainMenu(String email) {
        Intent intent = new Intent(LoginAc.this, SalaAc.class);
        intent.putExtra("USER_EMAIL", email);
        startActivity(intent);
        finish();
    }
}