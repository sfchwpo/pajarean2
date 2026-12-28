package com.example.data.local

import androidx.room.Embedded
import androidx.room.Relation

const val UNASSIGNED_GROUP_LABEL = "Sin asignar"
const val DEFAULT_GROUP_PREFIX = "Especie"

data class SpeciesCountLine(
    val label: String,
    val scientificName: String?,
    val count: Int,
    val isDefaultNumbered: Boolean,
    val isUnassigned: Boolean = false
)

data class CaptureWithDetails(
    @Embedded val capture: CaptureEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "capture_id"
    )
    val groups: List<SpeciesGroupEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "capture_id"
    )
    val boxes: List<DetectionBoxEntity>
) {
    val activeBoxes: List<DetectionBoxEntity>
        get() = boxes.filter { !it.isDeleted }

    val statusEnum: CaptureStatus
        get() = CaptureStatus.fromDb(capture.status)

    val coordSourceEnum: CoordSource
        get() = CoordSource.fromDb(capture.coordSource)

    /**
     * Human always has the last word: manual total override wins over box/detector count.
     */
    val effectiveTotal: Int
        get() = capture.countManual ?: activeBoxes.size

    /**
     * Any gap between manual total override and assigned active boxes goes into "Sin asignar"
     * so group totals always equal the capture total.
     */
    val unassignedCount: Int
        get() = (effectiveTotal - activeBoxes.size).coerceAtLeast(0)

    /**
     * Sorted highest count first, ready for frame stamping & History display.
     */
    val speciesSummary: List<SpeciesCountLine>
        get() {
            val countsByGroupId = activeBoxes.groupingBy { it.groupId }.eachCount()
            val lines = mutableListOf<SpeciesCountLine>()

            groups.sortedBy { it.sortOrder }.forEach { group ->
                val count = countsByGroupId[group.id] ?: 0
                if (count > 0) {
                    lines += SpeciesCountLine(
                        label = group.label,
                        scientificName = group.scientificName,
                        count = count,
                        isDefaultNumbered = group.isDefaultNumbered
                    )
                }
            }

            // Active boxes whose group_id is null or no longer matches a group
            val knownGroupIds = groups.mapTo(mutableSetOf()) { it.id }
            val orphanedCount = activeBoxes.count { it.groupId == null || it.groupId !in knownGroupIds }
            val totalUnassigned = orphanedCount + unassignedCount
            if (totalUnassigned > 0) {
                lines += SpeciesCountLine(
                    label = UNASSIGNED_GROUP_LABEL,
                    scientificName = null,
                    count = totalUnassigned,
                    isDefaultNumbered = false,
                    isUnassigned = true
                )
            }

            return lines.sortedWith(
                compareByDescending<SpeciesCountLine> { it.count }
                    .thenBy { if (it.isUnassigned) 1 else 0 }
                    .thenBy { it.label }
            )
        }

    /**
     * Stamp bottom band lines per spec:
     * If only one default group "Especie 1" exists, print only "Aves: N".
     * Otherwise print "<label> – <count>" lines plus "Total: N".
     */
    fun buildStampBottomLines(): List<String> {
        val summary = speciesSummary
        val total = effectiveTotal
        if (summary.size == 1 && summary.first().isDefaultNumbered && summary.first().label == "$DEFAULT_GROUP_PREFIX 1") {
            return listOf("Aves: $total")
        }
        val lines = summary.map { "${it.label} – ${it.count}" }.toMutableList()
        lines += "Total: $total"
        return lines
    }
}
