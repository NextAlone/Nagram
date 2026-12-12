package tw.nekomimi.nekogram.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.telegram.messenger.AndroidUtilities

object UIUtil {

    @JvmStatic
    fun runOnUIThread(runnable: Runnable) = AndroidUtilities.runOnUIThread(runnable)

    fun runOnUIThread(runnable: () -> Unit) = AndroidUtilities.runOnUIThread(runnable)

    @JvmStatic
    @JvmOverloads
    fun runOnIoDispatcher(runnable: Runnable, delay: Long = 0) {

        GlobalScope.launch(Dispatchers.IO) {

            delay(delay)

            runnable.run()

        }

    }

    fun runOnIoDispatcher(runnable: suspend () -> Unit) {

        GlobalScope.launch(Dispatchers.IO) {

            runnable()

        }

    }

}