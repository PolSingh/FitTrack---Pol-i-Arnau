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

        // Botó per sincronitzar: primer comprovem si tenim el permís de contactes
        // si no el tenim el demanem a l'usuari, si ja el tenim fem la sync directament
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

        binding.btnSyncSkip.setOnClickListener {
            goNext()
        }
    }

    // Aquest mètode s'executa automàticament quan l'usuari respon al diàleg de permisos
    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_READ_CONTACTS) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                doContactSync()
            } else {
                // L'usuari ha denegat el permís, saltem aquest pas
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
        // Consultem el ContentProvider de contactes del mòbil per obtenir els números de telèfon
        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )
        cursor?.use {
            val col = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                // Treiem tots els caràcters que no siguin dígits (espais, guions, etc.)
                val number = it.getString(col)?.filter { c -> c.isDigit() } ?: continue
                // Només processem números amb 9 o més dígits (descartem números invàlids)
                if (number.length >= 9) {
                    // Guardem el hash i no el número en clar, per protegir la privacitat
                    phoneHashes.add(sha256(number))
                }
            }
        }

        if (phoneHashes.isEmpty()) {
            Toast.makeText(this, "No s'han trobat contactes.", Toast.LENGTH_SHORT).show()
            goNext(); return
        }

        // Guardem els hashes al document de l'usuari a Firestore per poder fer matching
        db.collection("users").document(uid)
            .update("contactHashes", phoneHashes.toList(), "contactSynced", true)
            .addOnCompleteListener {
                findContactsOnApp(db, uid, phoneHashes.toList())
            }
    }

    /** Cerca usuaris a Firestore que tinguin el seu phoneHash en la nostra llista */
    private fun findContactsOnApp(db: FirebaseFirestore, uid: String, hashes: List<String>) {
        // Firestore "whereIn" accepta fins a 30 elements — particionem la llista en grups de 10
        val chunks = hashes.chunked(10)
        val found  = mutableListOf<String>()
        var pending = chunks.size

        chunks.forEach { chunk ->
            db.collection("users")
                .whereIn("phoneHash", chunk)
                .get()
                .addOnSuccessListener { docs ->
                    docs.forEach { doc ->
                        // Excloem el nostre propi uid per no trobar-nos a nosaltres mateixos
                        if (doc.id != uid) found.add(doc.id)
                    }
                    pending--
                    // Quan totes les peticions han acabat mostrem el resultat i continuem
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

    // Funció que converteix un text en un hash SHA-256 (cadena hexadecimal)
    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun goNext() {
        startActivity(Intent(this, DiscoveryActivity::class.java))
        finish()
    }
}