package edu.utcj.acceso.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.utcj.acceso.data.photo.StudentPhotoRepository
import edu.utcj.acceso.data.repository.AuthRepository
import edu.utcj.acceso.data.repository.StudentRepository
import edu.utcj.acceso.domain.model.Student
import edu.utcj.acceso.domain.model.StudentStatus
import edu.utcj.acceso.ui.components.AppListItem
import edu.utcj.acceso.ui.components.AppSearchField
import edu.utcj.acceso.ui.components.ConfirmDialog
import edu.utcj.acceso.ui.components.DangerButton
import edu.utcj.acceso.ui.components.DetailRow
import edu.utcj.acceso.ui.components.TonalButton
import edu.utcj.acceso.ui.photo.CredentialPhoto
import edu.utcj.acceso.ui.photo.PhotoCaptureDialog
import edu.utcj.acceso.ui.components.EmptyState
import edu.utcj.acceso.ui.components.IconBadge
import edu.utcj.acceso.ui.components.InitialsAvatar
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.SkeletonList
import edu.utcj.acceso.ui.components.StudentStatusChip
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.Spacing
import edu.utcj.acceso.util.TimeUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Filtros rápidos de la lista de alumnos. */
enum class StudentFilter(val label: String) {
    ALL("Todos"), APPROVED("Aprobados"), PENDING("Pendientes"), INACTIVE("Baja / suspendidos"), REJECTED("Rechazados");

    fun matches(s: StudentStatus): Boolean = when (this) {
        ALL -> true
        APPROVED -> s.allowsAccess()
        PENDING -> s == StudentStatus.PENDING
        INACTIVE -> s == StudentStatus.BAJA || s == StudentStatus.SUSPENDIDO
        REJECTED -> s == StudentStatus.REJECTED
    }
}

/** Filtro puro (probado en JVM): texto por matrícula/nombre/carrera, sin acentos ni mayúsculas. */
fun filterStudents(list: List<Student>, query: String, filter: StudentFilter): List<Student> {
    val q = normalizeSearch(query)
    return list.filter { s ->
        filter.matches(s.status) && (q.isEmpty() ||
            normalizeSearch(s.matricula).contains(q) ||
            normalizeSearch(s.nombre).contains(q) ||
            normalizeSearch(s.carrera).contains(q))
    }.sortedBy { it.nombre.lowercase() }
}

fun normalizeSearch(s: String): String =
    java.text.Normalizer.normalize(s.trim().lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

data class StudentsUi(
    val loading: Boolean = true,
    val query: String = "",
    val filter: StudentFilter = StudentFilter.ALL,
    val students: List<Student> = emptyList(),
    val counts: Map<StudentFilter, Int> = emptyMap(),
    /** Cambia cuando cambia alguna foto: el detalle la vuelve a leer. */
    val photoVersion: Int = 0
)

@HiltViewModel
class StudentsViewModel @Inject constructor(
    private val repo: StudentRepository,
    private val auth: AuthRepository,
    private val photos: StudentPhotoRepository
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(StudentFilter.ALL)

    val ui: StateFlow<StudentsUi> = combine(repo.observeAll(), query, filter, photos.changes) { all, q, f, pv ->
        StudentsUi(
            loading = false,
            query = q,
            filter = f,
            students = filterStudents(all, q, f),
            counts = StudentFilter.entries.associateWith { sf -> all.count { sf.matches(it.status) } },
            photoVersion = pv
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudentsUi())

    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: StudentFilter) { filter.value = f }
    /** Aprobar desde aquí también exige la foto recién tomada. */
    fun approve(m: String, jpeg: ByteArray) = viewModelScope.launch {
        photos.saveTaken(m, jpeg)
        repo.approve(m, auth.currentGuardName())
    }
    fun savePhoto(m: String, jpeg: ByteArray) = viewModelScope.launch { photos.saveTaken(m, jpeg) }
    fun reject(m: String) = viewModelScope.launch { repo.reject(m, auth.currentGuardName()) }
    fun delete(m: String) = viewModelScope.launch { repo.deleteStudentData(m) }

    /** La de esta caseta o, si hay red, la que tomó otra. */
    suspend fun photo(m: String): ImageBitmap? = photos.bitmap(m) ?: photos.refresh(m)
}

/** Foto pendiente de tomar en Alumnos; [approveAfter] = se toma para aprobar. */
private data class PhotoRequest(val student: Student, val approveAfter: Boolean)

@Composable
fun StudentsSection(vm: StudentsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val actions = LocalAdminActions.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var photoRequest by remember { mutableStateOf<PhotoRequest?>(null) }
    StudentsContent(
        ui = ui,
        snackbar = snackbar,
        onQuery = vm::setQuery,
        onFilter = vm::setFilter,
        loadPhoto = vm::photo,
        onTakePhoto = { photoRequest = PhotoRequest(it, approveAfter = false) },
        onApprove = { photoRequest = PhotoRequest(it, approveAfter = true) },
        onReject = { vm.reject(it.matricula); scope.launch { snackbar.showSnackbar("Registro de ${it.nombre} rechazado") } },
        onDelete = { vm.delete(it.matricula); scope.launch { snackbar.showSnackbar("Datos de ${it.nombre} eliminados") } },
        onManualEntry = { actions.onManualEntry(it.matricula) }
    )
    photoRequest?.let { req ->
        val s = req.student
        PhotoCaptureDialog(
            studentName = s.nombre,
            onUse = { photo ->
                photoRequest = null
                if (req.approveAfter) vm.approve(s.matricula, photo.jpeg) else vm.savePhoto(s.matricula, photo.jpeg)
                scope.launch { snackbar.showSnackbar(if (req.approveAfter) "${s.nombre} aprobado" else "Foto de ${s.nombre} guardada") }
            },
            onDismiss = { photoRequest = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentsContent(
    ui: StudentsUi,
    snackbar: SnackbarHostState? = null,
    onQuery: (String) -> Unit,
    onFilter: (StudentFilter) -> Unit,
    onApprove: (Student) -> Unit,
    onReject: (Student) -> Unit,
    onDelete: (Student) -> Unit,
    onManualEntry: (Student) -> Unit,
    loadPhoto: suspend (String) -> ImageBitmap? = { null },
    onTakePhoto: (Student) -> Unit = {}
) {
    var selected by remember { mutableStateOf<Student?>(null) }
    SectionScaffold(
        title = "Alumnos",
        subtitle = "${ui.counts[StudentFilter.ALL] ?: 0} registrados",
        snackbarHostState = snackbar
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = Spacing.screenCompact)) {
                AppSearchField(ui.query, onQuery, "Buscar alumno o matrícula", Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(Spacing.sm))
            FilterRow(StudentFilter.entries, ui.filter, { it.label + (ui.counts[it]?.let { c -> " · $c" } ?: "") }, onFilter)
            when {
                ui.loading -> SkeletonList(modifier = Modifier.padding(horizontal = Spacing.screenCompact))
                ui.students.isEmpty() -> EmptyState(
                    title = if (ui.query.isBlank() && ui.filter == StudentFilter.ALL) "Aún no hay alumnos" else "Sin resultados",
                    message = if (ui.query.isBlank() && ui.filter == StudentFilter.ALL)
                        "Aparecen aquí en cuanto se registran desde su teléfono y los apruebas en caseta."
                    else "Prueba con otra búsqueda o cambia el filtro.",
                    modifier = Modifier.fillMaxSize(),
                    illustration = if (ui.query.isNotBlank()) {
                        { IconBadge(Icons.Rounded.SearchOff, Tone.Neutral, size = 72.dp) }
                    } else {
                        { edu.utcj.acceso.ui.components.EmptyBoxIllustration(Modifier.height(140.dp).widthIn(max = 180.dp)) }
                    }
                )
                else -> LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xxl)) {
                    items(ui.students, key = { it.matricula }) { s ->
                        AppListItem(
                            title = s.nombre,
                            subtitle = "${s.matricula}${if (s.carrera.isNotBlank()) " · ${s.carrera}" else ""}",
                            leading = { InitialsAvatar(s.nombre) },
                            trailing = {
                                Column(horizontalAlignment = Alignment.End) {
                                    StudentStatusChip(s.status)
                                    if (!s.hasQrKey) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("Sin QR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                            onClick = { selected = s },
                            modifier = Modifier.padding(horizontal = Spacing.sm)
                        )
                    }
                }
            }
        }
    }

    selected?.let { s ->
        val photo by produceState<ImageBitmap?>(null, s.matricula, ui.photoVersion) { value = loadPhoto(s.matricula) }
        StudentDetailSheet(
            student = s,
            photo = photo,
            onTakePhoto = { onTakePhoto(s); selected = null },
            onDismiss = { selected = null },
            onApprove = { onApprove(s); selected = null },
            onReject = { onReject(s); selected = null },
            onDelete = { onDelete(s); selected = null },
            onManualEntry = { onManualEntry(s); selected = null }
        )
    }
}

@Composable
fun <T> FilterRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.screenCompact),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        items(options.size) { i ->
            val o = options[i]
            FilterChip(
                selected = o == selected,
                onClick = { onSelect(o) },
                label = { Text(label(o)) },
                leadingIcon = if (o == selected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.height(18.dp)) }
                } else null
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentDetailSheet(
    student: Student,
    photo: ImageBitmap?,
    onTakePhoto: () -> Unit,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onManualEntry: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmReject by remember { mutableStateOf(false) }
    var confirmPhoto by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = Spacing.xl).navigationBarsPadding().padding(bottom = Spacing.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CredentialPhoto(photo, student.nombre, Modifier.width(72.dp)) { InitialsAvatar(student.nombre, size = 56.dp) }
                Spacer(Modifier.width(Spacing.lg))
                Column(Modifier.weight(1f)) {
                    Text(student.nombre, style = MaterialTheme.typography.titleLarge)
                    Text(student.matricula, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StudentStatusChip(student.status)
            }
            Spacer(Modifier.height(Spacing.lg))
            DetailRow("Carrera", student.carrera.ifBlank { "—" }, icon = Icons.Rounded.School)
            DetailRow("QR registrado", if (student.hasQrKey) "Sí (llave pública guardada)" else "No: debe mostrar su QR de registro", icon = Icons.Rounded.QrCode2)
            student.correo?.let { DetailRow("Correo", it, icon = Icons.Rounded.Email) }
            DetailRow("Registro", TimeUtil.formatShortDate(student.createdAtMs), icon = Icons.Rounded.CalendarMonth)
            DetailRow(
                "Consentimiento",
                if (student.consentTimestampMs > 0) "v${student.consentVersion} · ${TimeUtil.formatShortDate(student.consentTimestampMs)}" else "—",
                icon = Icons.Rounded.VerifiedUser
            )
            student.approvedByGuard?.let { g ->
                DetailRow("Revisado por", "$g${student.approvedAtMs?.let { " · " + TimeUtil.formatShortDate(it) } ?: ""}", icon = Icons.Rounded.Badge)
            }
            Spacer(Modifier.height(Spacing.xl))
            if (student.status == StudentStatus.PENDING || student.status == StudentStatus.REJECTED) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    PrimaryButton("Aprobar", onApprove, Modifier.weight(1f), icon = Icons.Rounded.Check)
                    if (student.status == StudentStatus.PENDING) {
                        SecondaryButton("Rechazar", { confirmReject = true }, Modifier.weight(1f), icon = Icons.Rounded.Block)
                    }
                }
                Spacer(Modifier.height(Spacing.md))
            }
            TonalButton(if (photo == null) "Tomar foto" else "Cambiar foto", { confirmPhoto = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.AddAPhoto)
            Spacer(Modifier.height(Spacing.md))
            SecondaryButton("Registrar entrada manual", onManualEntry, Modifier.fillMaxWidth(), icon = Icons.Rounded.PersonAddAlt1)
            Spacer(Modifier.height(Spacing.md))
            DangerButton("Eliminar datos del alumno", { confirmDelete = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.DeleteForever)
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "¿Eliminar datos de ${student.nombre}?",
            message = "Se borrarán su registro, su foto y su llave pública: sus QR dejarán de funcionar y tendrá que registrarse de nuevo. La bitácora se conserva.",
            confirmText = "Eliminar",
            destructive = true,
            icon = Icons.Rounded.DeleteForever,
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; onDelete() }
        )
    }
    if (confirmPhoto) {
        ConfirmDialog(
            title = "¿${student.nombre} está aquí?",
            message = "Toma la foto solo con el alumno enfrente y después de revisar su credencial física. Reemplaza la que tenga y la verá en su credencial.",
            confirmText = "Abrir cámara",
            icon = Icons.Rounded.AddAPhoto,
            onDismiss = { confirmPhoto = false },
            onConfirm = { confirmPhoto = false; onTakePhoto() }
        )
    }
    if (confirmReject) {
        ConfirmDialog(
            title = "¿Rechazar registro?",
            message = "Los QR de ${student.nombre} serán rechazados hasta que se apruebe.",
            confirmText = "Rechazar",
            destructive = true,
            icon = Icons.Rounded.Block,
            onDismiss = { confirmReject = false },
            onConfirm = { confirmReject = false; onReject() }
        )
    }
}
