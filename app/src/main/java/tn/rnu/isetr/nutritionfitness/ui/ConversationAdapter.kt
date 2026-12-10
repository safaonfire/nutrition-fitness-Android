package tn.rnu.isetr.nutritionfitness.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ConversationResume

class ConversationAdapter(
    private val onClick: (ConversationResume) -> Unit,
    private val onLongClick: (ConversationResume) -> Unit
) : RecyclerView.Adapter<ConversationAdapter.ViewHolder>() {

    private var items: List<ConversationResume> = emptyList()

    fun submitList(newItems: List<ConversationResume>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_conversation, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val emojiView: TextView = itemView.findViewById(R.id.itemConvEmoji)
        private val nameView: TextView = itemView.findViewById(R.id.itemConvName)
        private val dateView: TextView = itemView.findViewById(R.id.itemConvDate)
        private val typeView: TextView = itemView.findViewById(R.id.itemConvType)
        private val previewView: TextView = itemView.findViewById(R.id.itemConvPreview)
        private val unreadBadge: TextView = itemView.findViewById(R.id.itemConvUnreadBadge)

        fun bind(item: ConversationResume) {
            val isCoach = item.proType.equals("coach", ignoreCase = true)
            emojiView.text = if (isCoach) "💪" else "🥗"
            nameView.text = item.proNom
            typeView.text = if (isCoach) "Coach sportif" else "Nutritionniste"
            dateView.text = formatIsoDateTime(item.dateDernier)
            previewView.text = item.dernierMessage?.takeIf { it.isNotBlank() }
                ?: "Appuyez pour démarrer la discussion"

            if (item.nonLus > 0) {
                unreadBadge.visibility = View.VISIBLE
                unreadBadge.text = if (item.nonLus == 1) "1 non lu" else "${item.nonLus} non lus"
            } else {
                unreadBadge.visibility = View.GONE
            }

            itemView.setOnClickListener { onClick(item) }
            itemView.setOnLongClickListener {
                onLongClick(item)
                true
            }
        }
    }
}
