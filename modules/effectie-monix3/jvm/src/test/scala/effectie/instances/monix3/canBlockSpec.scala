package effectie.instances.monix3

import cats.effect.{Blocker, ContextShift}
import effectie.core.CanBlock
import effectie.testing.TestTimeouts
import hedgehog._
import hedgehog.runner._
import monix.eval.Task
import monix.execution.Scheduler

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{Executors, ThreadFactory}
import scala.concurrent.Await

/** @author Kevin Lee
  * @since 2026-12-12
  */
object canBlockSpec extends Properties {
  override def tests: List[Test] = List(
    property("test CanBlock[Task].blockingOf should return the value", testBlockingOfReturnsValue),
    example(
      "test CanBlock[Task].blockingOf should run on the Blocker and then go back to the default Scheduler",
      testBlockingOfRunsOnBlocker,
    ),
    example("test CanBlock[Task].blockingOf should not run before the Task runs", testBlockingOfIsLazy),
    example("test CanBlock[Task].blockingOf should return the error from the thunk", testBlockingOfReturnsError),
  )

  private val ComputePrefix  = "effectie-test-compute-"
  private val BlockingPrefix = "effectie-test-blocking-"

  private val WaitFor = TestTimeouts.MaxWait

  @SuppressWarnings(Array("org.wartremover.warts.Throw"))
  def throwThrowable[A](throwable: => Throwable): A =
    throw throwable // scalafix:ok DisableSyntax.throw

  private def namedThreadFactory(prefix: String): ThreadFactory = new ThreadFactory {
    private val count = new AtomicInteger(0)

    override def newThread(r: Runnable): Thread = {
      val thread = new Thread(r, prefix + count.incrementAndGet().toString)
      thread.setDaemon(true)
      thread
    }
  }

  /** The Scheduler uses the compute pool and the Blocker uses the blocking pool.
    * Both pools have named threads, so a test can tell which pool runs the code.
    */
  private def withPools[A](test: (Scheduler, CanBlock[Task]) => A): A = {
    val computeEs  = Executors.newFixedThreadPool(2, namedThreadFactory(ComputePrefix))
    val blockingEs = Executors.newCachedThreadPool(namedThreadFactory(BlockingPrefix))
    try {
      val scheduler: Scheduler                      = Scheduler(computeEs)
      implicit val contextShift: ContextShift[Task] = Task.contextShift(scheduler)
      implicit val blocker: Blocker                 = Blocker.liftExecutorService(blockingEs)
      test(scheduler, canBlock.taskCanBlock)
    } finally {
      computeEs.shutdown()
      blockingEs.shutdown()
    }
  }

  private def run[A](task: Task[A], scheduler: Scheduler): A =
    Await.result(task.executeAsync.runToFuture(scheduler), WaitFor)

  private def currentThreadName(): String = Thread.currentThread().getName

  def testBlockingOfReturnsValue: Property =
    for {
      n <- Gen.int(Range.linear(Int.MinValue, Int.MaxValue)).log("n")
    } yield withPools { (scheduler, canBlock) =>
      run(canBlock.blockingOf(n), scheduler) ==== n
    }

  def testBlockingOfRunsOnBlocker: Result =
    withPools { (scheduler, canBlock) =>
      run(
        for {
          before   <- Task(currentThreadName())
          blocking <- canBlock.blockingOf(currentThreadName())
          after    <- Task(currentThreadName())
        } yield Result.all(
          List(
            Result
              .assert(before.startsWith(ComputePrefix))
              .log(s"Task before blockingOf should run on the compute pool, but it ran on $before"),
            Result
              .assert(blocking.startsWith(BlockingPrefix))
              .log(s"blockingOf should run on the Blocker, but it ran on $blocking"),
            Result
              .assert(after.startsWith(ComputePrefix))
              .log(s"Task after blockingOf should run on the compute pool, but it ran on $after"),
          )
        ),
        scheduler,
      )
    }

  def testBlockingOfIsLazy: Result =
    withPools { (scheduler, canBlock) =>
      val counter       = new AtomicInteger(0)
      val task          = canBlock.blockingOf(counter.incrementAndGet())
      val beforeRunning = counter.get()
      val result        = run(task, scheduler)
      Result.all(
        List(
          (beforeRunning ==== 0).log("blockingOf should not run the thunk before the Task runs"),
          (result ==== 1).log("blockingOf should run the thunk once"),
          (counter.get() ==== 1).log("blockingOf should run the thunk once"),
        )
      )
    }

  def testBlockingOfReturnsError: Result =
    withPools { (scheduler, canBlock) =>
      val expected = new RuntimeException("test error")
      val actual   = run(canBlock.blockingOf[Int](throwThrowable[Int](expected)).attempt, scheduler)
      actual ==== Left(expected)
    }

}
