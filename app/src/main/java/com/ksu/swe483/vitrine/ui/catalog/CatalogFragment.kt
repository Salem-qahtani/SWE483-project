package com.ksu.swe483.vitrine.ui.catalog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.ksu.swe483.vitrine.databinding.FragmentPlaceholderBinding

/**
 * TODO: teammate B — replace this placeholder with the categories/products list, search and filters (FR3, FR4, FR5).
 * Keep the class name and package: MainActivity already opens this Fragment from the bottom nav.
 * Follow the pattern in ui/vitrine/VitrineFragment.kt (ViewModel + loading/error/empty views).
 */
class CatalogFragment : Fragment() {

    private var _binding: FragmentPlaceholderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
