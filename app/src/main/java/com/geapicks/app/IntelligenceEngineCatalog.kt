package com.geapicks.app

/**
 * Catálogo central de capacidades de Gea-piks.
 *
 * Este archivo solo describe y selecciona motores: no descarga modelos,
 * no procesa imágenes y no realiza llamadas de red.
 * Las capacidades futuras permanecen marcadas como PLANNED hasta que
 * exista una implementación real y haya superado las pruebas.
 */
enum class IntelligenceTask {
    PHOTO_ENHANCEMENT,
    COLOR_GRADING,
    FACE_DETECTION,
    BACKGROUND_SEGMENTATION,
    OBJECT_REMOVAL,
    PHOTO_RESTORATION,
    IMAGE_GENERATION
}

enum class EngineMode {
    ON_DEVICE,
    CLOUD
}

enum class EngineStatus {
    AVAILABLE,
    PLANNED
}

data class EngineDescriptor(
    val id: String,
    val displayName: String,
    val mode: EngineMode,
    val tasks: Set<IntelligenceTask>,
    val status: EngineStatus,
    val requiresDownload: Boolean = false,
    val memoryFriendly: Boolean = true
)

object IntelligenceEngineCatalog {

    /**
     * El motor clásico es liviano y funciona sin descargar modelos.
     * La mejora automática básica ya está implementada en el editor.
     */
    val engines: List<EngineDescriptor> = listOf(
        EngineDescriptor(
            id = "classic_photo_tools",
            displayName = "Herramientas fotográficas locales",
            mode = EngineMode.ON_DEVICE,
            tasks = setOf(
                IntelligenceTask.PHOTO_ENHANCEMENT,
                IntelligenceTask.COLOR_GRADING
            ),
            status = EngineStatus.AVAILABLE
        ),
        EngineDescriptor(
            id = "llama_assistant",
            displayName = "Asistente Llama",
            mode = EngineMode.ON_DEVICE,
            tasks = emptySet(),
            status = EngineStatus.PLANNED,
            requiresDownload = true
        ),
        EngineDescriptor(
            id = "face_detection",
            displayName = "Detección de rostros",
            mode = EngineMode.ON_DEVICE,
            tasks = setOf(IntelligenceTask.FACE_DETECTION),
            status = EngineStatus.AVAILABLE
        ),
        EngineDescriptor(
            id = "background_segmentation",
            displayName = "Separación de fondos",
            mode = EngineMode.ON_DEVICE,
            tasks = setOf(IntelligenceTask.BACKGROUND_SEGMENTATION),
            status = EngineStatus.AVAILABLE,
            requiresDownload = false
        ),
        EngineDescriptor(
            id = "photo_restoration",
            displayName = "Restauración fotográfica",
            mode = EngineMode.ON_DEVICE,
            tasks = setOf(IntelligenceTask.PHOTO_RESTORATION),
            status = EngineStatus.PLANNED,
            requiresDownload = true,
            memoryFriendly = false
        ),
        EngineDescriptor(
            id = "object_removal",
            displayName = "Eliminación inteligente de objetos",
            mode = EngineMode.ON_DEVICE,
            tasks = setOf(IntelligenceTask.OBJECT_REMOVAL),
            status = EngineStatus.PLANNED,
            requiresDownload = true,
            memoryFriendly = false
        ),
        EngineDescriptor(
            id = "cloud_creative_tools",
            displayName = "Herramientas creativas en la nube",
            mode = EngineMode.CLOUD,
            tasks = setOf(
                IntelligenceTask.OBJECT_REMOVAL,
                IntelligenceTask.PHOTO_RESTORATION,
                IntelligenceTask.IMAGE_GENERATION
            ),
            status = EngineStatus.PLANNED,
            memoryFriendly = true
        )
    )

    fun availableEngines(): List<EngineDescriptor> =
        engines.filter { it.status == EngineStatus.AVAILABLE }

    /**
     * La nube solo se considera cuando el usuario la solicita expresamente.
     * Por defecto se prioriza el procesamiento local.
     */
    fun findEngine(
        task: IntelligenceTask,
        userRequestedCloud: Boolean = false
    ): EngineDescriptor? {
        val candidates = engines.filter { engine ->
            engine.status == EngineStatus.AVAILABLE &&
                task in engine.tasks &&
                (engine.mode == EngineMode.ON_DEVICE ||
                    (userRequestedCloud && engine.mode == EngineMode.CLOUD))
        }

        return candidates.firstOrNull()
    }
}
