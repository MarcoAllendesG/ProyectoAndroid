package com.example.rolin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.rolin.databinding.FragmentCampaignPanelBinding
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch

/**
 * Fragmento encargado de mostrar el panel general del dungeon master,
 * desplegando el código único de la sala, permitiendo copiarlo al portapapeles
 * y mostrando en tiempo real los jugadores conectados con sus estadísticas vitales.
 */
class CampaignPanelFragment : Fragment() {

    private var _binding: FragmentCampaignPanelBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DungeonMasterViewModel by activityViewModels()
    private lateinit var playerAdapter: PlayerAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCampaignPanelBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        displayCampaignData()
        setupListeners()
        setupPlayersList()
        observePlayers()
    }

    /**
     * Asigna el código de campaña activo desde el ViewModel hacia la interfaz visual.
     */
    private fun displayCampaignData() {
        binding.tvCampaignCode.text = viewModel.campaignCode
    }

    private fun setupListeners() {
        binding.btnCopyCode.setOnClickListener {
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Código RPG", viewModel.campaignCode)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(requireContext(), "¡Código copiado al portapapeles!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupPlayersList() {
        playerAdapter = PlayerAdapter()
        binding.rvPlayers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlayers.adapter = playerAdapter
    }

    /**
     * Observa el StateFlow de jugadores en tiempo real desde Firestore.
     */
    private fun observePlayers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.players.collect { listaJugadores ->
                    playerAdapter.submitList(listaJugadores)

                    if (listaJugadores.isEmpty()) {
                        binding.tvPlayersStatus.visibility = View.VISIBLE
                        binding.rvPlayers.visibility = View.GONE
                    } else {
                        binding.tvPlayersStatus.visibility = View.GONE
                        binding.rvPlayers.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /**
     * Adaptador interno para mostrar la tarjeta de resumen de cada jugador conectado.
     */
    private class PlayerAdapter : RecyclerView.Adapter<PlayerAdapter.PlayerViewHolder>() {

        private var items: List<PlayerSummary> = emptyList()

        fun submitList(newList: List<PlayerSummary>) {
            items = newList
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlayerViewHolder {
            val context = parent.context
            val card = MaterialCardView(context).apply {
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(8, 8, 8, 12)
                }
                radius = 24f
                cardElevation = 6f
                setContentPadding(32, 24, 32, 24)
            }

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }

            val tvHeader = TextView(context).apply {
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
            }

            val tvDetails = TextView(context).apply {
                textSize = 14f
                setTextColor(Color.parseColor("#616161"))
            }

            val tvStats = TextView(context).apply {
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#2E7D32"))
                setPadding(0, 12, 0, 0)
            }

            container.addView(tvHeader)
            container.addView(tvDetails)
            container.addView(tvStats)
            card.addView(container)

            return PlayerViewHolder(card, tvHeader, tvDetails, tvStats)
        }

        override fun onBindViewHolder(holder: PlayerViewHolder, position: Int) {
            val player = items[position]
            holder.tvHeader.text = "${player.nombre} (Nvl ${player.nivel.ifBlank { "1" }})"

            val infoSecundaria = listOf(player.raza, player.clase)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            holder.tvDetails.text = if (infoSecundaria.isNotEmpty()) infoSecundaria else player.email

            holder.tvStats.text = "❤️ Vida: ${player.vidaActual}/${player.vidaMax}   |   💧 Maná: ${player.manaActual}/${player.manaMax}"
        }

        override fun getItemCount(): Int = items.size

        class PlayerViewHolder(
            view: View,
            val tvHeader: TextView,
            val tvDetails: TextView,
            val tvStats: TextView
        ) : RecyclerView.ViewHolder(view)
    }
}