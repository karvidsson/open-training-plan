package app.opentraining

import android.app.Application
import app.opentraining.data.Repository
import app.opentraining.training.WorkoutController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class OpenTrainingApp : Application() {
    lateinit var repo: Repository
        private set
    lateinit var workout: WorkoutController
        private set
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        repo = Repository(this)
        workout = WorkoutController(this, repo, scope)
        app.opentraining.training.RestService.createChannel(this)
        app.opentraining.update.onAppStart(this)
    }
}
