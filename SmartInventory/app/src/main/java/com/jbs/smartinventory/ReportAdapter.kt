package com.jbs.smartinventory

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ReportAdapter(private val reportList: List<ReportItem>) :
    RecyclerView.Adapter<ReportAdapter.ReportViewHolder>() {

    class ReportViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val productName: TextView = itemView.findViewById(R.id.txtProductName)
        val action: TextView = itemView.findViewById(R.id.txtAction)
        val quantity: TextView = itemView.findViewById(R.id.txtQuantity)
        val date: TextView = itemView.findViewById(R.id.txtDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_report, parent, false)
        return ReportViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val item = reportList[position]
        holder.productName.text = "Name: ${item.productName}"
        holder.action.text = "Action: ${item.action}"
        holder.quantity.text = "Quantity: ${item.quantity}"
        holder.date.text = "Date: ${item.date}"
    }

    override fun getItemCount(): Int = reportList.size
}
