package tn.rnu.isetr.nutritionfitness.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.MessageDto
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

class MessageAdapter : RecyclerView.Adapter<MessageAdapter.MessageViewHolder>() {

    private var items: List<MessageDto> = emptyList()

    fun submitList(newItems: List<MessageDto>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return if (items[position].expediteur.equals("CLIENT", ignoreCase = true)) {
            VIEW_TYPE_CLIENT
        } else {
            VIEW_TYPE_PRO
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val layoutId = if (viewType == VIEW_TYPE_CLIENT) {
            R.layout.item_message_client
        } else {
            R.layout.item_message_pro
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
        return MessageViewHolder(view)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class MessageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val contentText: TextView = itemView.findViewById(R.id.msgContent)
        private val dateText: TextView = itemView.findViewById(R.id.msgDate)

        fun bind(item: MessageDto) {
            contentText.text = item.contenu
            dateText.text = formatIsoDateTime(item.dateEnvoi)
        }
    }

    companion object {
        private const val VIEW_TYPE_PRO = 0
        private const val VIEW_TYPE_CLIENT = 1
    }
}

internal fun formatIsoDateTime(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    if (clean.isBlank()) return ""
    val dateTime = try {
        LocalDateTime.parse(clean)
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(clean).toLocalDateTime()
        } catch (_: Exception) {
            return clean.take(16).replace('T', ' ')
        }
    }
    return if (dateTime.toLocalDate() == LocalDate.now()) {
        dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        dateTime.format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
    }
}
