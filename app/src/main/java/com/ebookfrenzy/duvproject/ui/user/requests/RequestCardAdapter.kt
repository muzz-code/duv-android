package com.ebookfrenzy.duvproject.ui.user.requests

import com.ebookfrenzy.duvproject.ui.common.CardMeta
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ebookfrenzy.duvproject.R
import com.ebookfrenzy.duvproject.data.remote.dto.HireRequestDto
import com.ebookfrenzy.duvproject.databinding.ItemRequestCardBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Request cards (Figma "User > Request"): used in the Request grid and the Home row ([fixedWidthPx]).
 * [loadPhoto] fetches an entertainer's photo by path and size.
 */
class RequestCardAdapter(
    private val scope: CoroutineScope,
    private val loadPhoto: suspend (path: String, sizePx: Int) -> Bitmap?,
    private val onOpen: (HireRequestDto) -> Unit,
    private val fixedWidthPx: Int? = null,
) : ListAdapter<HireRequestDto, RequestCardAdapter.Holder>(Diff) {

    class Holder(val binding: ItemRequestCardBinding) : RecyclerView.ViewHolder(binding.root) {
        var photoJob: Job? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemRequestCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        CardMeta.fit(binding.requestWhere)
        fixedWidthPx?.let { binding.root.layoutParams.width = it }
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val request = getItem(position)
        val context = root.context
        requestStatus.setText(RequestText.statusLabel(request.status))
        requestStatus.setTextColor(ContextCompat.getColor(context, RequestText.statusColor(request.status)))
        requestName.text = RequestText.name(request)
        requestPrice.text = RequestText.price(request)
        requestWhen.text = RequestText.cardWhen(context, request)
        requestWhere.text = RequestText.cardWhere(request)
        root.setOnClickListener { onOpen(request) }
        root.contentDescription = context.getString(
            R.string.requests_card_description, requestName.text, requestStatus.text, requestPrice.text,
            requestWhen.text.toString().replace('\n', ' '),
        )
        requestPhoto.setImageResource(R.drawable.img_setup_photo_placeholder)
        holder.photoJob?.cancel()
        val path = request.entertainer.photoUrl ?: return@with
        val size = context.resources.getDimensionPixelSize(R.dimen.requests_photo)
        holder.photoJob = scope.launch { loadPhoto(path, size)?.let(requestPhoto::setImageBitmap) }
    }

    private object Diff : DiffUtil.ItemCallback<HireRequestDto>() {
        override fun areItemsTheSame(a: HireRequestDto, b: HireRequestDto) = a.id == b.id
        override fun areContentsTheSame(a: HireRequestDto, b: HireRequestDto) = a == b
    }
}
