package com.studylock.kiosk

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class SessionAdapter : RecyclerView.Adapter<SessionAdapter.SessionViewHolder>() {

    private val items = mutableListOf<StudySession>()

    fun submitList(newItems: List<StudySession>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_session, parent, false)
        return SessionViewHolder(view)
    }

    override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class SessionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvSubject: TextView = itemView.findViewById(R.id.tvItemSubject)
        private val tvDate: TextView = itemView.findViewById(R.id.tvItemDate)
        private val tvDuration: TextView = itemView.findViewById(R.id.tvItemDuration)

        fun bind(session: StudySession) {
            tvSubject.text = session.subject
            tvDate.text = session.formattedDate
            tvDuration.text = session.durationMinutes.toString()
        }
    }
}
