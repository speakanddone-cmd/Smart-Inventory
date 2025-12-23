package com.jbs.smartinventory

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ItemAdapter(private val itemList: List<Item>) :
    RecyclerView.Adapter<ItemAdapter.ItemViewHolder>() {

    class ItemViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtItemName: TextView = itemView.findViewById(R.id.txtItemName)
        val txtStock: TextView = itemView.findViewById(R.id.txtStock)
        val txtPurchases: TextView = itemView.findViewById(R.id.txtPurchases)
        val txtSales: TextView = itemView.findViewById(R.id.txtSales)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_row, parent, false)
        return ItemViewHolder(view)
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val item = itemList[position]

        holder.txtItemName.text = item.name
        holder.txtStock.text = "Stock: ${item.stock}"

        val purchasesText = item.purchases?.take(2)?.joinToString(", ") ?: "-"
        val salesText = item.sales?.take(2)?.joinToString(", ") ?: "-"

        holder.txtPurchases.text = "Purchases: $purchasesText"
        holder.txtSales.text = "Sales: $salesText"
    }

    override fun getItemCount(): Int = itemList.size
}
