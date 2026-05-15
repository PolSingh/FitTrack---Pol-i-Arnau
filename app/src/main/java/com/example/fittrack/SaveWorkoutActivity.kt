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

    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var durationSecs = 0L
    private var volumeKg     = 0f
    private var totalSets    = 0
    private var workoutId    = ""
    private var isPublic     = true
    private var selectedPhotoUri: Uri? = null
    private var selectedPhotoBase64: String? = null

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            try {
                val inputStream = contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                val resized = android.graphics.Bitmap.createScaledBitmap(bitmap, 600, 400, true)
                val outputStream = java.io.ByteArrayOutputStream()
                resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, outputStream)
                selectedPhotoBase64 = "data:image/jpeg;base64," +
                    android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)

                val ivPreview = findViewById<ImageView>(R.id.ivPhotoPreview)
                val placeholder = findViewById<LinearLayout>(R.id.layoutPhotoPlaceholder)
                ivPreview.visibility = android.view.View.VISIBLE
                placeholder.visibility = android.view.View.GONE
                Glide.with(this).load(uri).centerCrop().into(ivPreview)
                findViewById<TextView>(R.id.tvAddPhotoLabel).text = "Canviar foto"
            } catch (e: Exception) {
                Toast.makeText(this, "Error carregant la foto", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_save_workout)

        durationSecs = intent.getLongExtra("durationSecs", 0L)
        volumeKg     = intent.getFloatExtra("volumeKg", 0f)
        totalSets    = intent.getIntExtra("totalSets", 0)
        workoutId    = intent.getStringExtra("workoutId") ?: ""
        val workoutName = intent.getStringExtra("workoutName") ?: "Entrenament"

        // Títol
        val tvTitle = findViewById<TextView>(R.id.tvWorkoutTitle)
        tvTitle.text = workoutName

        // Esborrar títol
        findViewById<ImageView>(R.id.btnClearTitle).setOnClickListener {
            tvTitle.text = ""
        }

        // Stats
        val m = durationSecs / 60
        val h = m / 60
        findViewById<TextView>(R.id.tvDuration).text = if (h > 0) "${h}h ${m % 60}min" else "${m}min"
        findViewById<TextView>(R.id.tvVolume).text   = "${"%.0f".format(volumeKg)} kg"
        findViewById<TextView>(R.id.tvSets).text     = totalSets.toString()

        // Data
        val dateStr = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date())
        findViewById<TextView>(R.id.tvDate).text = dateStr

        // Afegir foto
        findViewById<LinearLayout>(R.id.btnAddPhoto).setOnClickListener {
            pickPhoto.launch("image/*")
        }

        // Visibilitat
        updateVisibilityLabel()
        findViewById<LinearLayout>(R.id.btnVisibility).setOnClickListener {
            showVisibilityDialog()
        }

        // Tornar
        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        // Descartar
        findViewById<TextView>(R.id.btnDiscard).setOnClickListener {
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle("Descartar entrenament")
                .setMessage("Segur que vols descartar aquest entrenament? Es perdrà tota la informació.")
                .setPositiveButton("Descartar") { _, _ ->
                    WorkoutManager.discard()
                    setResult(Activity.RESULT_OK)
                    finish()
                }
                .setNegativeButton("Cancel·lar", null)
                .show()
        }

        // Guardar
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave).setOnClickListener {
            publishWorkout()
        }
    }

    private fun updateVisibilityLabel() {
        findViewById<TextView>(R.id.tvVisibility).text = if (isPublic) "Tothom" else "Privat"
    }

    private fun showVisibilityDialog() {
        val options = arrayOf("Tothom  — visible per a tots els usuaris", "Privat  — només visible per a tu")
        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle("Visibilitat de l'entrenament")
            .setSingleChoiceItems(options, if (isPublic) 0 else 1) { dialog, which ->
                isPublic = (which == 0)
                updateVisibilityLabel()
                dialog.dismiss()
            }
            .show()
    }

    private fun publishWorkout() {
        val uid = auth.currentUser?.uid ?: return
        val workoutName = (findViewById<TextView>(R.id.tvWorkoutTitle).text?.toString()
            ?: "Entrenament").ifBlank { "Entrenament" }
        val description = findViewById<EditText>(R.id.etDescription).text?.toString()?.trim() ?: ""

        val m = durationSecs / 60
        val h = m / 60
        val durationStr = if (h > 0) "${h}h ${m % 60}min" else "${m}min"

        if (!isPublic) {
            // Guardar privat: no crear post, només missatge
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

        // Publicar al feed
        db.collection("users").document(uid).get().addOnSuccessListener { userDoc ->
            val username = userDoc.getString("username")
                ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
            val userPhoto = userDoc.getString("photoUrl") ?: ""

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
                "timestamp"     to System.currentTimeMillis()
            )
            if (selectedPhotoBase64 != null) {
                post["postPhoto"] = selectedPhotoBase64!!
            }

            db.collection("posts").add(post).addOnSuccessListener {
                // Incrementar comptador
                db.collection("users").document(uid)
                    .update("workoutCount", FieldValue.increment(1))
                Toast.makeText(this, "Entrenament publicat!", Toast.LENGTH_SHORT).show()
                WorkoutManager.discard()
                setResult(Activity.RESULT_OK)
                finish()
            }.addOnFailureListener {
                Toast.makeText(this, "Error publicant: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
