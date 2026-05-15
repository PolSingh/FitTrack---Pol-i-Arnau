package com.fittrack.app.ui.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.fittrack.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class SaveWorkoutActivity : AppCompatActivity() {

    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i l'autenticació
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Variables que guarden les dades de l'entrenament que volem guardar
    private var durationSecs = 0L
    private var volumeKg     = 0f
    private var totalSets    = 0
    private var workoutId    = ""
    // Variable que indica si l'entrenament es publicarà públicament o serà privat
    private var isPublic     = true
    // URI de la foto seleccionada de la galeria
    private var selectedPhotoUri: Uri? = null
    // Foto en format Base64 per guardar-la a Firestore com a String
    private var selectedPhotoBase64: String? = null

    // Launcher per obrir la galeria i seleccionar una foto per a l'entrenament
    private val pickPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            try {
                // Llegim la imatge seleccionada i la descodifiquem en un Bitmap
                val inputStream = contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                // Redimensionem la imatge a 600x400 per reduir la mida del fitxer
                val resized = android.graphics.Bitmap.createScaledBitmap(bitmap, 600, 400, true)
                val outputStream = java.io.ByteArrayOutputStream()
                // Comprimim la imatge en JPEG amb qualitat 75% per estalviar espai
                resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, outputStream)
                // Convertim la imatge a Base64 per poder-la guardar com a text a Firestore
                selectedPhotoBase64 = "data:image/jpeg;base64," +
                    android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)

                // Mostrem la previsualització de la foto i amaguem el placeholder
                val ivPreview = findViewById<ImageView>(R.id.ivPhotoPreview)
                val placeholder = findViewById<LinearLayout>(R.id.layoutPhotoPlaceholder)
                ivPreview.visibility = android.view.View.VISIBLE
                placeholder.visibility = android.view.View.GONE
                // Carguem la imatge al ImageView amb Glide aplicant un retall centrat
                Glide.with(this).load(uri).centerCrop().into(ivPreview)
                // Canviem el text del botó per indicar que es pot canviar la foto
                findViewById<TextView>(R.id.tvAddPhotoLabel).text = "Canviar foto"
            } catch (e: Exception) {
                Toast.makeText(this, "Error carregant la foto", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_save_workout)

        // Obtenim les dades de l'entrenament que ens arriben per Intent
        durationSecs = intent.getLongExtra("durationSecs", 0L)
        volumeKg     = intent.getFloatExtra("volumeKg", 0f)
        totalSets    = intent.getIntExtra("totalSets", 0)
        workoutId    = intent.getStringExtra("workoutId") ?: ""
        val workoutName = intent.getStringExtra("workoutName") ?: "Entrenament"

        // Títol: mostrem el nom de l'entrenament al TextView editable
        val tvTitle = findViewById<TextView>(R.id.tvWorkoutTitle)
        tvTitle.text = workoutName

        // Quan es prem el botó d'esborrar buidem el títol de l'entrenament
        findViewById<ImageView>(R.id.btnClearTitle).setOnClickListener {
            tvTitle.text = ""
        }

        // Stats: calculem i mostrem la durada, volum i sèries de l'entrenament
        val m = durationSecs / 60
        val h = m / 60
        // Mostrem la durada en format hores i minuts si supera una hora, sinó només minuts
        findViewById<TextView>(R.id.tvDuration).text = if (h > 0) "${h}h ${m % 60}min" else "${m}min"
        findViewById<TextView>(R.id.tvVolume).text   = "${"%.0f".format(volumeKg)} kg"
        findViewById<TextView>(R.id.tvSets).text     = totalSets.toString()

        // Data: formatem la data i hora actual amb el format "d MMM yyyy, h:mm a"
        val dateStr = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date())
        findViewById<TextView>(R.id.tvDate).text = dateStr

        // Afegir foto: quan es prem el botó obrim la galeria per seleccionar una imatge
        findViewById<LinearLayout>(R.id.btnAddPhoto).setOnClickListener {
            pickPhoto.launch("image/*")
        }

        // Visibilitat: mostrem l'estat actual i permetem canviar-lo
        updateVisibilityLabel()
        findViewById<LinearLayout>(R.id.btnVisibility).setOnClickListener {
            showVisibilityDialog()
        }

        // Quan es prem el botó de tornar enrere tanquem l'activitat
        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        // Quan es prem el botó de descartar mostrem un diàleg de confirmació
        findViewById<TextView>(R.id.btnDiscard).setOnClickListener {
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle("Descartar entrenament")
                .setMessage("Segur que vols descartar aquest entrenament? Es perdrà tota la informació.")
                .setPositiveButton("Descartar") { _, _ ->
                    // Si l'usuari confirma, descartem l'entrenament i tanquem l'activitat
                    WorkoutManager.discard()
                    setResult(Activity.RESULT_OK)
                    finish()
                }
                .setNegativeButton("Cancel·lar", null)
                .show()
        }

        // Quan es prem el botó de guardar publiquem l'entrenament
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave).setOnClickListener {
            publishWorkout()
        }
    }

    // Funció que actualitza el text de visibilitat segons si l'entrenament és públic o privat
    private fun updateVisibilityLabel() {
        findViewById<TextView>(R.id.tvVisibility).text = if (isPublic) "Tothom" else "Privat"
    }

    // Funció que mostra un diàleg per triar la visibilitat de l'entrenament
    private fun showVisibilityDialog() {
        val options = arrayOf("Tothom  — visible per a tots els usuaris", "Privat  — només visible per a tu")
        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle("Visibilitat de l'entrenament")
            // Marquem l'opció que ja estava seleccionada com a activa
            .setSingleChoiceItems(options, if (isPublic) 0 else 1) { dialog, which ->
                isPublic = (which == 0)
                updateVisibilityLabel()
                dialog.dismiss()
            }
            .show()
    }

    // Funció principal que guarda o publica l'entrenament a Firestore
    private fun publishWorkout() {
        val uid = auth.currentUser?.uid ?: return
        // Obtenim el nom de l'entrenament del TextView, si és buit posem "Entrenament"
        val workoutName = (findViewById<TextView>(R.id.tvWorkoutTitle).text?.toString()
            ?: "Entrenament").ifBlank { "Entrenament" }
        val description = findViewById<EditText>(R.id.etDescription).text?.toString()?.trim() ?: ""

        // Calculem la durada en format text per guardar-la a Firestore
        val m = durationSecs / 60
        val h = m / 60
        val durationStr = if (h > 0) "${h}h ${m % 60}min" else "${m}min"

        if (!isPublic) {
            // Guardar privat: actualitzem el document existent sense crear cap post al feed
            db.collection("workouts").document(workoutId)
                .update("name", workoutName, "description", description, "visibility", "private")
                .addOnCompleteListener {
                    Toast.makeText(this, "Entrenament guardat!", Toast.LENGTH_SHORT).show()
                    WorkoutManager.discard()
                    setResult(Activity.RESULT_OK)
                    finish()
                }
            return
        }

        // Publicar al feed: primer obtenim les dades de l'usuari per afegir-les al post
        db.collection("users").document(uid).get().addOnSuccessListener { userDoc ->
            // Obtenim el nom d'usuari, si no n'hi ha usem el de l'email o "usuari"
            val username = userDoc.getString("username")
                ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
            val userPhoto = userDoc.getString("photoUrl") ?: ""

            // Creem el mapa amb totes les dades del post que es publicarà al feed
            val post = hashMapOf(
                "userId"        to uid,
                "username"      to username,
                "userPhotoUrl"  to userPhoto,
                "workoutName"   to workoutName,
                "description"   to description,
                "duration"      to durationStr,
                "volume"        to "${"%.1f".format(volumeKg)} kg",
                "records"       to 0,
                "likes"         to 0,
                "comments"      to 0,
                "workoutId"     to workoutId,
                "visibility"    to "public",
                // Guardem el timestamp en mil·lisegons per poder ordenar els posts per data
                "timestamp"     to System.currentTimeMillis()
            )
            // Si l'usuari ha seleccionat una foto l'afegim al post en format Base64
            if (selectedPhotoBase64 != null) {
                post["postPhoto"] = selectedPhotoBase64!!
            }

            // Afegim el post a la col·lecció "posts" de Firestore
            db.collection("posts").add(post).addOnSuccessListener {
                // Incrementem el comptador d'entrenaments de l'usuari amb FieldValue.increment
                db.collection("users").document(uid)
                    .update("workoutCount", FieldValue.increment(1))
                Toast.makeText(this, "Entrenament publicat!", Toast.LENGTH_SHORT).show()
                WorkoutManager.discard()
                setResult(Activity.RESULT_OK)
                finish()
            }.addOnFailureListener {
                // Si hi ha un error en publicar mostrem el missatge d'error a l'usuari
                Toast.makeText(this, "Error publicant: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}