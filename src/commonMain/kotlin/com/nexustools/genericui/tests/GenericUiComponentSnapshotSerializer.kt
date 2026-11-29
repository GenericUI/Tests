package com.nexustools.genericui.tests

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.knode.jest.snapshot.SnapshotSerializer

/**
 * Deterministic `knode:jest` [SnapshotSerializer] for GenericUI [AbstractComponent] trees and
 * [RoboNodeInteraction] handles.
 */
class GenericUiComponentSnapshotSerializer : SnapshotSerializer {

    override fun test(value: Any?): Boolean =
        value is AbstractComponent || value is RoboNodeInteraction

    override fun print(
        value: Any?,
        serialize: (Any?, Int) -> String,
        indent: Int
    ): String {
        val component = when (value) {
            is AbstractComponent -> value
            is RoboNodeInteraction -> value.component
            else -> null
        } ?: return "null"
        return buildString {
            appendComponentTree(this, component, indent, serialize)
        }
    }

    private fun appendComponentTree(
        sb: StringBuilder,
        component: AbstractComponent,
        indent: Int,
        serialize: (Any?, Int) -> String
    ) {
        val pad = "  ".repeat(indent)
        val tagName = component::class.simpleName ?: "Component"
        sb.append(pad).append('<').append(tagName)
        val id = component.id
        if (!id.isNullOrBlank()) {
            sb.append(" id=\"").append(id).append('"')
        }
        val cssClass = component.getClass()
        if (!cssClass.isNullOrBlank()) {
            sb.append(" class=\"").append(cssClass).append('"')
        }
        if (!component.isVisible) {
            sb.append(" visible=\"false\"")
        }
        if (!component.isEnabled) {
            sb.append(" enabled=\"false\"")
        }
        val text = RoboComponentTreeFinder.extractText(component).trim()
        val children = if (component is AbstractContainer) component.children else emptyList()
        if (children.isEmpty() && text.isEmpty()) {
            sb.append(" />")
            return
        }
        sb.append('>')
        if (text.isNotEmpty() && children.isEmpty()) {
            sb.append(text).append("</").append(tagName).append('>')
            return
        }
        sb.append('\n')
        if (text.isNotEmpty()) {
            sb.append("  ".repeat(indent + 1)).append(serialize(text, indent + 1)).append('\n')
        }
        for (child in children) {
            appendComponentTree(sb, child, indent + 1, serialize)
            sb.append('\n')
        }
        sb.append(pad).append("</").append(tagName).append('>')
    }
}
