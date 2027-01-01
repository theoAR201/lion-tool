// Dialog to show logger output
@Composable
fun LogsDialog(vm: LionViewModel, onDismiss: () -> Unit) {
    val logs = vm.loggerString
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton("Close") { onDismiss() }
        }
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            contentPadding = { 0.dp }
        ) {
            Text("Logger Output", style = MaterialTheme.typography.titleSmall)
            Divider()
            ScrollableColumn(
                modifier = Modifier
                    .fillMaxSize(verticalScroll = rememberScrollState()),
                innerPadding = 8.dp
            ) {
                logs.forEach { log ->
                    Text(log, style = MaterialTheme.typography.body2)
                }
            }
        }
    }
}
