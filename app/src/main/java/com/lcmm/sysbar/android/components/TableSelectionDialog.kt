package com.lcmm.sysbar.android.components

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.models.Table
import androidx.core.graphics.drawable.toDrawable

class TableSelectionDialog(
    private val tables: List<Table>,
    private val onTableSelected: (Table) -> Unit,
    private val onDismissRequest: () -> Unit = {}
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialogView = layoutInflater.inflate(R.layout.change_table_dialog, null, false)

        val titleText = dialogView.findViewById<TextView>(R.id.dialogTitle)
        val closeButton = dialogView.findViewById<Button>(R.id.closeButton)
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.tableListRecyclerView)
        val emptyText = dialogView.findViewById<TextView>(R.id.emptyStateText)

        titleText.text = getString(R.string.table_selection_title)
        closeButton.setOnClickListener {
            dismiss()
            onDismissRequest()
        }

        val availableTables = tables.filter { it.isBusy == false }

        if (availableTables.isEmpty()) {
            emptyText.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            emptyText.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
            recyclerView.layoutManager = GridLayoutManager(requireContext(), 2)
            recyclerView.adapter = TableSelectionAdapter(availableTables) { table ->
                dismiss()
                onTableSelected(table)
            }
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .create()

        dialog.window?.requestFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        dialog.setCanceledOnTouchOutside(true)
        return dialog
    }
}

private class TableSelectionAdapter(
    private val tables: List<Table>,
    private val onClick: (Table) -> Unit
) : RecyclerView.Adapter<TableSelectionAdapter.TableViewHolder>() {

    class TableViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tableName: TextView = itemView.findViewById(R.id.tableChoiceName)
        val tableStatus: TextView = itemView.findViewById(R.id.tableChoiceStatus)
        val selectButton: Button = itemView.findViewById(R.id.selectTableButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TableViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.change_table_item, parent, false)
        return TableViewHolder(view)
    }

    override fun onBindViewHolder(holder: TableViewHolder, position: Int) {
        val table = tables[position]
        holder.tableName.text = table.name
        holder.tableStatus.text = "Disponible"
        holder.tableStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.success))

        holder.selectButton.setOnClickListener {
            onClick(table)
        }
    }

    override fun getItemCount(): Int = tables.size
}
