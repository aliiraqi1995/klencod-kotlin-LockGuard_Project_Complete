package com.guard.lockscreen.ui

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.guard.lockscreen.databinding.ItemCaptureBinding
import com.guard.lockscreen.model.CaptureRecord

class CaptureAdapter(
    private var items: List<CaptureRecord>,
    private val onShareClick: (CaptureRecord) -> Unit,
    private val onDeleteClick: (CaptureRecord) -> Unit
) : RecyclerView.Adapter<CaptureAdapter.CaptureViewHolder>() {

    inner class CaptureViewHolder(val binding: ItemCaptureBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CaptureViewHolder {
        val binding = ItemCaptureBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CaptureViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CaptureViewHolder, position: Int) {
        val record = items[position]
        with(holder.binding) {
            val bitmap = BitmapFactory.decodeFile(record.file.absolutePath)
            ivCapturePhoto.setImageBitmap(bitmap)
            tvCaptureTimestamp.text = "الوقت والتاريخ: ${record.formattedDateTime}"
            tvCaptureReason.text = "السبب: ${record.reasonLabel}"

            btnSharePhoto.setOnClickListener { onShareClick(record) }
            btnDeletePhoto.setOnClickListener { onDeleteClick(record) }
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateItems(newItems: List<CaptureRecord>) {
        items = newItems
        notifyDataSetChanged()
    }
}
