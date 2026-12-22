package com.smartcampus.smartattend.ui.home

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.smartcampus.smartattend.R
import com.smartcampus.smartattend.data.model.DashboardActivityItem
import com.smartcampus.smartattend.data.model.DashboardCourse
import com.smartcampus.smartattend.data.model.DashboardMetric
import com.smartcampus.smartattend.databinding.ItemActivityCardBinding
import com.smartcampus.smartattend.databinding.ItemCourseCardBinding
import com.smartcampus.smartattend.databinding.ItemMetricCardBinding

class MetricsAdapter(
    private val onMetricClick: (DashboardMetric) -> Unit
) : RecyclerView.Adapter<MetricsAdapter.MetricViewHolder>() {

    private var items: List<DashboardMetric> = emptyList()

    fun submitList(newItems: List<DashboardMetric>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MetricViewHolder {
        val binding = ItemMetricCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MetricViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MetricViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class MetricViewHolder(private val binding: ItemMetricCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: DashboardMetric) {
            binding.tvMetricLabel.text = item.label
            binding.tvMetricValue.text = item.value
            binding.tvMetricHint.text = item.hint
            binding.root.setOnClickListener { onMetricClick(item) }
        }
    }
}

class CoursesAdapter(
    private val onCourseClick: (DashboardCourse) -> Unit
) : RecyclerView.Adapter<CoursesAdapter.CourseViewHolder>() {

    private var items: List<DashboardCourse> = emptyList()

    fun submitList(newItems: List<DashboardCourse>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CourseViewHolder {
        val binding = ItemCourseCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CourseViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CourseViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class CourseViewHolder(private val binding: ItemCourseCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(course: DashboardCourse) {
            val ctx = binding.root.context
            binding.tvCourseCode.text = course.code
            binding.tvCourseTitle.text = course.title
            binding.tvCourseSubtitle.text = "${course.subtitle} • ${course.attended}/${course.total}"
            binding.tvCourseStatus.text = course.status

            val isLow = course.percentage < 75
            val statusColor = if (isLow) R.color.status_error else R.color.status_success
            binding.tvCourseStatus.setTextColor(ContextCompat.getColor(ctx, statusColor))

            binding.pbCourseAttendance.progress = course.percentage.coerceIn(0, 100)
            val tint = if (isLow) R.color.status_error else R.color.brand_secondary
            binding.pbCourseAttendance.progressTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, tint))

            binding.tvCoursePct.text = "${course.percentage}%"
            binding.root.setOnClickListener { onCourseClick(course) }
        }
    }
}

class ActivityAdapter(
    private val onActivityClick: (DashboardActivityItem) -> Unit
) : RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder>() {

    private var items: List<DashboardActivityItem> = emptyList()

    fun submitList(newItems: List<DashboardActivityItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ActivityViewHolder {
        val binding = ItemActivityCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ActivityViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ActivityViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ActivityViewHolder(private val binding: ItemActivityCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: DashboardActivityItem) {
            val ctx = binding.root.context
            binding.tvActivityTitle.text = item.title
            binding.tvActivityMeta.text = item.meta
            binding.tvActivityBadge.text = item.badge

            val badgeColor = when {
                item.isLive -> R.color.brand_secondary
                item.badge.equals("ABSENT", ignoreCase = true) -> R.color.status_error
                else -> R.color.brand_primary
            }
            binding.tvActivityBadge.setTextColor(ContextCompat.getColor(ctx, badgeColor))
            binding.root.setOnClickListener { onActivityClick(item) }
        }
    }
}
