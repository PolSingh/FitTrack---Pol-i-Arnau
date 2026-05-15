package com.fittrack.app.ui.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.fittrack.app.databinding.ActivityEditProfileBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()
    private var selectedImageUri: Uri? = null

    // Launcher modern per obrir la galeria i rebre la imatge seleccionada
    // Substitueix el vell startActivityForResult per obrir imatges
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            binding.ivProfilePhoto.visibility = View.VISIBLE
            binding.tvAvatarEdit.visibility   = View.GONE
            // Mostrem la imatge seleccionada en format circular amb Glide
            Glide.with(this).load(uri).circleCrop().into(binding.ivProfilePhoto)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        // Obrim el selector d'imatges filtrat per imatges
        binding.btnChangePhoto.setOnClickListener { pickImage.launch("image/*") }
        binding.btnSave.setOnClickListener { saveProfile() }

        loadCurrentProfile()
    }

    // Carreguem les dades actuals de l'usuari des de Firestore per pre-omplir els camps
    private fun loadCurrentProfile() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val username = doc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: ""
                val photoUrl = doc.getString("photoUrl") ?: ""
                val bio      = doc.getString("bio")      ?: ""
                val website  = doc.getString("website")  ?: ""

                binding.etUsername.setText(username)
                binding.etBio.setText(bio)
                binding.etWebsite.setText(website)
                binding.tvAvatarEdit.text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

                if (photoUrl.isNotEmpty()) {
                    binding.ivProfilePhoto.visibility = View.VISIBLE
                    binding.tvAvatarEdit.visibility   = View.GONE
                    // Les fotos es poden guardar com a Base64 o com a URL normal
                    // comprovem el format per carregar-les correctament
                    if (photoUrl.startsWith("data:image")) {
                        try {
                            val base64Data = photoUrl.substringAfter(",")
                            val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            Glide.with(this).load(bmp).circleCrop().into(binding.ivProfilePhoto)
                        } catch (e: Exception) {
                            binding.ivProfilePhoto.visibility = View.GONE
                            binding.tvAvatarEdit.visibility   = View.VISIBLE
                        }
                    } else {
                        Glide.with(this).load(photoUrl).circleCrop().into(binding.ivProfilePhoto)
                    }
                }
            }
    }

    private fun saveProfile() {
        val uid      = auth.currentUser?.uid ?: return
        val username = binding.etUsername.text?.toString()?.trim() ?: ""
        val bio      = binding.etBio.text?.toString()?.trim() ?: ""
        val website  = binding.etWebsite.text?.toString()?.trim() ?: ""

        if (username.isEmpty()) {
            Toast.makeText(this, "El nom d'usuari no pot estar buit", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSave.isEnabled = false

        if (selectedImageUri != null) {
            try {
                // Redimensionem la imatge a 200x200 i la comprimim al 70% per no ocupar massa espai
                // La convertim a Base64 per guardar-la directament a Firestore sense Firebase Storage
                val inputStream = contentResolver.openInputStream(selectedImageUri!!)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                val resized = android.graphics.Bitmap.createScaledBitmap(bitmap, 200, 200, true)
                val outputStream = java.io.ByteArrayOutputStream()
                resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, outputStream)
                val base64 = android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)
                val photoData = "data:image/jpeg;base64,$base64"

                saveToFirestore(uid, username, bio, website, photoData)
            } catch (e: Exception) {
                Toast.makeText(this, "Error processant la foto", Toast.LENGTH_SHORT).show()
                // Si falla el processament de la foto guardem igualment la resta de dades
                saveToFirestore(uid, username, bio, website, null)
            }
        } else {
            saveToFirestore(uid, username, bio, website, null)
        }
    }

    private fun saveToFirestore(uid: String, username: String, bio: String, website: String, photoUrl: String?) {
        val data = hashMapOf<String, Any>(
            "username" to username,
            "bio"      to bio,
            "website"  to website
        )
        // Només afegim la foto si n'hi ha una de nova, si no deixem la que ja hi havia
        if (photoUrl != null) data["photoUrl"] = photoUrl

        // SetOptions.merge() actualitza només els camps indicats sense esborrar la resta del document
        db.collection("users").document(uid).set(data, SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(this, "Perfil actualitzat!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.progressBar.visibility = View.GONE
                binding.btnSave.isEnabled = true
            }
    }
}