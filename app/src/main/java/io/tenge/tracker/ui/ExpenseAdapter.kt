package io.tenge.tracker.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.tenge.tracker.data.ExpenseWithCategory
import io.tenge.tracker.databinding.ItemExpenseBinding
import io.tenge.tracker.domain.Money

class ExpenseAdapter(
    private val onClick: (ExpenseWithCategory) -> Unit,
    private val onDelete: (ExpenseWithCategory) -> Unit,
) : ListAdapter<ExpenseWithCategory, ExpenseAdapter.Holder>(DIFF) {

    class Holder(val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemExpenseBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            itemEmoji.text = item.categoryEmoji
            itemCategory.text = item.categoryName
            itemAmount.text = Money.formatWithCurrency(item.amountTiyin)
            itemDate.text = item.date.toString()
            itemNote.text = item.note
            itemNote.visibility = if (item.note.isBlank()) android.view.View.GONE
                                  else android.view.View.VISIBLE
            expenseRow.setOnClickListener { onClick(item) }
            itemDelete.setOnClickListener { onDelete(item) }
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<ExpenseWithCategory>() {
            override fun areItemsTheSame(a: ExpenseWithCategory, b: ExpenseWithCategory) =
                a.id == b.id

            override fun areContentsTheSame(a: ExpenseWithCategory, b: ExpenseWithCategory) =
                a == b
        }
    }
}
