package com.fittrack.app.ui.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.fittrack.app.databinding.ActivityContactSyncBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.security.MessageDigest

class ContactSyncActivity : AppCompatActivity() {

    private lateinit var binding: ActivityContactSyncBinding
    private val PERM_READ_CONTACTS = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactSyncBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Sí, sincronitza
        binding.btnSyncYes.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED
            ) {
                doContactSync()
            } else {
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.READ_CONTACTS), PERM_READ_CONTACTS
                )
            }
        }

        // Saltar
        binding.btnSyncSkip.setOnClickListener {
            goNext()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_READ_CONTACTS) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                doContactSync()
            } else {
                Toast.makeText(this, "Sincronització de contactes omesa.", Toast.LENGTH_SHORT).show()
                goNext()
            }
        }
    }

    /** Llegeix els contactes, hash SHA-256 dels números, guarda a Firestore */
    private fun doContactSync() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: run { goNext(); return }
        val db  = FirebaseFirestore.getInstance()

        val phoneHashes = mutableSetOf<String>()
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )
        cursor?.use {
            val col = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val number = it.getString(col)?.filter { c -> c.isDigit() } ?: continue
                if (number.length >= 9) {
                    phoneHashes.add(sha256(number))
                }
            }
        }

        if (phoneHashes.isEmpty()) {
            Toast.makeText(this, "No s'han trobat contactes.", Toast.LENGTH_SHORT).show()
            goNext(); return
        }

        // Guarda els hashes al document de l'usuari per matching futur
        db.collection("users").document(uid)
            .update("contactHashes", phoneHashes.toList(), "contactSynced", true)
            .addOnCompleteListener {
                // Cerca usuaris que tinguin phoneHash coincident
                findContactsOnApp(db, uid, phoneHashes.toList())
            }
    }

    /** Cerca usuaris a Firestore que tinguin el seu phoneHash en la nostra llista */
    private fun findContactsOnApp(db: FirebaseFirestore, uid: String, hashes: List<String>) {
        // Firestore "whereIn" accepta fins a 30 elements — particionem si cal
        val chunks = hashes.chunked(10)
        val found  = mutableListOf<String>()
        var pending = chunks.size

        chunks.forEach { chunk ->
            db.collection("users")
                .whereIn("phoneHash", chunk)
                .get()
                .addOnSuccessListener { docs ->
                    docs.forEach { doc ->
                        if (doc.id != uid) found.add(doc.id)
                    }
                    pending--
                    if (pending == 0) {
                        val msg = if (found.isNotEmpty())
                            "S'han trobat ${found.size} contacte(s) a FitTrack!"
                        else "Cap contacte teu usa FitTrack encara."
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        goNext()
                    }
                }
                .addOnFailureListener { pending--; if (pending == 0) goNext() }
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun goNext() {
        startActivity(Intent(this, DiscoveryActivity::class.java))
        finish()
    }
}