package com.example.Bluetoothapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.bluetoothapp.R

class MainActivity : AppCompatActivity() {

    private lateinit var bluetoothSwitch: Switch
    private lateinit var statusTextView: TextView
    private lateinit var bluetoothAdapter: BluetoothAdapter

    // Launcher pour demander la permission BLUETOOTH_CONNECT (API 31+)
    private lateinit var requestConnectPermissionLauncher: ActivityResultLauncher<String>

    // Launcher pour l'activation du Bluetooth via l'intent système
    private lateinit var enableBluetoothLauncher: ActivityResultLauncher<Intent>

    // -------------------------------------------------------------------------
    // 1. RECEVEUR DE BROADCAST POUR METTRE À JOUR LE STATUT
    // -------------------------------------------------------------------------
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                updateUiForBluetoothState(state)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. LIFECYCLE DE L'ACTIVITÉ
    // -------------------------------------------------------------------------
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Référence à la mise en page activity_main.xml
        setContentView(R.layout.activity_main)

        // Initialisation des vues
        bluetoothSwitch = findViewById(R.id.bluetoothSwitch)
        statusTextView = findViewById(R.id.statusTextView)

        // Initialisation de l'adaptateur Bluetooth
        val bluetoothManager: BluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        // Initialisation des Launchers
        setupPermissionLaunchers()

        // Gérer l'état initial du Switch
        updateUiForBluetoothState(bluetoothAdapter.state)

        // Définir l'écouteur du Switch
        bluetoothSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                enableBluetooth()
            } else {
                disableBluetooth()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Enregistrer le BroadcastReceiver pour écouter les changements d'état
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        registerReceiver(bluetoothStateReceiver, filter)
    }

    override fun onPause() {
        super.onPause()
        // Désenregistrer le BroadcastReceiver
        unregisterReceiver(bluetoothStateReceiver)
    }

    // -------------------------------------------------------------------------
    // 3. GESTION DES PERMISSIONS ET DES LANCEMENTS D'ACTIVITÉ
    // -------------------------------------------------------------------------
    private fun setupPermissionLaunchers() {
        // Gère le résultat de la demande de permission (BLUETOOTH_CONNECT)
        requestConnectPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted: Boolean ->
            if (isGranted) {
                // Si la permission est accordée, demander l'activation du Bluetooth
                requestEnableBluetooth()
            } else {
                // Permission refusée, rétablir le Switch à OFF
                bluetoothSwitch.isChecked = false
                updateStatusText("Permission 'CONNECT' refusée.")
            }
        }

        // Gère le résultat de l'activation du Bluetooth (l'intent système)
        enableBluetoothLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                updateStatusText("Activation en cours...")
            } else {
                // L'utilisateur a refusé d'activer le Bluetooth
                bluetoothSwitch.isChecked = false
                updateStatusText("Activation refusée par l'utilisateur.")
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. LOGIQUE D'ACTIVATION / DÉSACTIVATION
    // -------------------------------------------------------------------------

    private fun enableBluetooth() {
        if (bluetoothAdapter.isEnabled) {
            updateStatusText("Bluetooth déjà activé.")
            return
        }

        // Android 12 (API 31) ou supérieur nécessite BLUETOOTH_CONNECT runtime permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                requestEnableBluetooth()
            } else {
                requestConnectPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        } else {
            // Versions antérieures (moins de S/31) n'ont besoin que du Manifeste
            @Suppress("DEPRECATION")
            requestEnableBluetooth()
        }
    }

    // @SuppressLint est nécessaire car bluetoothAdapter.disable() est déprécié,
    // mais c'est toujours la méthode recommandée pour désactiver directement
    @SuppressLint("MissingPermission")
    private fun disableBluetooth() {
        if (bluetoothAdapter.isEnabled) {
            bluetoothAdapter.disable()
        } else {
            updateStatusText("Bluetooth déjà désactivé.")
            bluetoothSwitch.isChecked = false
        }
    }

    // Envoie l'intent système pour demander l'activation du Bluetooth à l'utilisateur
    @SuppressLint("MissingPermission")
    private fun requestEnableBluetooth() {
        val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
        enableBluetoothLauncher.launch(enableIntent)
    }

    // -------------------------------------------------------------------------
    // 5. MISE À JOUR DE L'INTERFACE UTILISATEUR
    // -------------------------------------------------------------------------
    private fun updateUiForBluetoothState(state: Int) {
        when (state) {
            BluetoothAdapter.STATE_ON -> {
                bluetoothSwitch.isChecked = true
                updateStatusText("Statut : Activé (ON)")
            }
            BluetoothAdapter.STATE_OFF -> {
                bluetoothSwitch.isChecked = false
                updateStatusText("Statut : Désactivé (OFF)")
            }
            BluetoothAdapter.STATE_TURNING_ON -> {
                updateStatusText("Statut : Activation en cours...")
            }
            BluetoothAdapter.STATE_TURNING_OFF -> {
                updateStatusText("Statut : Désactivation en cours...")
            }
            else -> {
                updateStatusText("Statut : Inconnu / Erreur")
            }
        }
    }

    private fun updateStatusText(text: String) {
        statusTextView.text = text
    }
}
