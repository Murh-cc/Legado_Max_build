package io.legado.app.ui.book.audio

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.data.appDb
import io.legado.app.databinding.DialogAudioPlaylistBinding
import io.legado.app.databinding.ItemAudioPlaylistBinding
import io.legado.app.model.AudioPlay
import io.legado.app.model.BookCover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class AudioPlaylistItem(
    val title: String,
    val subtitle: String,
    val cover: String,
    val index: Int
)

/**
 * 全屏播放列表。直链音频显示 tracks；书库音频显示章节列表。
 */
class AudioPlaylistDialog : DialogFragment() {

    private var _binding: DialogAudioPlaylistBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, android.R.style.Theme_DeviceDefault_Light_NoActionBar)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogAudioPlaylistBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.ivBack.setOnClickListener { dismiss() }

        val directTracks = AudioPlay.directTracks
        val book = AudioPlay.book
        if (directTracks != null) {
            val fallbackCover = book?.coverUrl.orEmpty()
            val items = directTracks.mapIndexed { index, track ->
                AudioPlaylistItem(
                    title = track.title.ifBlank { "第${index + 1}首" },
                    subtitle = book?.name.orEmpty(),
                    cover = track.cover.ifBlank { fallbackCover },
                    index = index
                )
            }
            showItems(items)
        } else if (book != null) {
            viewLifecycleOwner.lifecycleScope.launch {
                val items = withContext(Dispatchers.IO) {
                    val cover = BookCover.getDisplayCover(book).orEmpty()
                    appDb.bookChapterDao.getChapterList(book.bookUrl).map { chapter ->
                        AudioPlaylistItem(
                            title = chapter.title.ifBlank { "第${chapter.index + 1}集" },
                            subtitle = book.author.takeIf { it.isNotBlank() } ?: book.name,
                            cover = cover,
                            index = chapter.index
                        )
                    }
                }
                if (_binding != null) showItems(items)
            }
        } else {
            dismiss()
        }
    }

    private fun showItems(items: List<AudioPlaylistItem>) {
        binding.tvCount.text = getString(R.string.audio_playlist_count, items.size)
        binding.recyclerView.adapter = AudioPlaylistAdapter(items, AudioPlay.durChapterIndex)
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundDrawable(ColorDrawable(Color.WHITE))
            setDimAmount(0f)
        }
    }

    override fun onDestroyView() {
        binding.recyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private inner class AudioPlaylistAdapter(
        private val items: List<AudioPlaylistItem>,
        private val selectedIndex: Int
    ) : RecyclerView.Adapter<AudioPlaylistAdapter.Holder>() {

        inner class Holder(val binding: ItemAudioPlaylistBinding) :
            RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val itemBinding = ItemAudioPlaylistBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
            )
            return Holder(itemBinding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.binding.tvTitle.text = item.title
            holder.binding.tvSubtitle.text = item.subtitle
            holder.binding.ivPlaying.visibility =
                if (item.index == selectedIndex) View.VISIBLE else View.GONE
            BookCover.load(
                holder.itemView.context,
                item.cover,
                sourceOrigin = AudioPlay.bookSource?.bookSourceUrl
            ).into(holder.binding.ivCover)
            holder.itemView.setOnClickListener {
                AudioPlay.skipTo(item.index)
                dismiss()
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
