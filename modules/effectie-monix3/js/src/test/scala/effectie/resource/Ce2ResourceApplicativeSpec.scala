package effectie.resource

import scala.annotation.nowarn
import effectie.instances.monix3.resource.taskUseResource
import cats.syntax.all._
import cats.{Applicative, Eq}
import effectie.testing.cats.LawsF
import effectie.testing.cats.LawsF.EqF
import effectie.testing.{FutureTools, RandomGens, TestTimeouts}
import munit.Assertions

import scala.concurrent._
import scala.concurrent.duration._

import monix.eval.Task

/** @author Kevin Lee
  * @since 2023-05-22
  */
@nowarn("cat=deprecation")
class Ce2ResourceApplicativeSpec extends munit.FunSuite with FutureTools {

  implicit val ec: ExecutionContext = globalExecutionContext

  import monix.execution.Scheduler.Implicits.global

  override val munitTimeout: FiniteDuration = TestTimeouts.MaxWait

  final type F[A] = Task[A]
  final val F = Task // scalafix:ok DisableSyntax.noFinalVal

  implicit def releasableResourceEq[G[*]](
    implicit eq: Eq[G[Int]],
    toF: Int => G[Int],
    ur: UseResource[G],
  ): Eq[ReleasableResource[G, Int]] =
    (resource1, resource2) => eq.eqv(resource1.use(toF), resource2.use(toF))

  implicit val resourceMaker: ResourceMaker[F] = Ce2ResourceMaker.maker[F]

  implicit val toF: Int => F[Int] = F.delay(_)

  implicit def eqF: EqF[ReleasableResource[F, *], Int] =
    (a, b) => a.flatMap(aVal => b.map(aVal === _))

  test("test Applicative Law - Identity for ReleasableResource[F, *]") {
    val n = 123

    LawsF
      .ApplicativeLaws
      .identity[ReleasableResource[F, *], Int](Ce2Resource.pure[F, Int](n))
      .use[Unit](result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  test("test Applicative Law - Composition for ReleasableResource[F, *]") {
    LawsF
      .ApplicativeLaws
      .composition[ReleasableResource[F, *], Int, Int, Int](
        genReleasableResourceFunctor[F](Ce2Resource.pure[F, Int]),
        genA(),
        genA(),
      )
      .use(result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  test("test Applicative Law - IdentityAp for ReleasableResource[F, *]") {
    val n = 123
    LawsF
      .ApplicativeLaws
      .identityAp[ReleasableResource[F, *], Int](Ce2Resource.pure[F, Int](n))
      .use(result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  test("test Applicative Law - Homomorphism for ReleasableResource[F, *]") {
    val n = RandomGens.genRandomInt()
    LawsF
      .ApplicativeLaws
      .homomorphism[ReleasableResource[F, *], Int, Int](
        genA(),
        n,
      )
      .use(result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  test("test Applicative Law - Interchange for ReleasableResource[F, *]") {
    val n = RandomGens.genRandomInt()
    LawsF
      .ApplicativeLaws
      .interchange[ReleasableResource[F, *], Int, Int](
        n,
        Ce2Resource.pure(genA()),
      )
      .use(result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  test("test Applicative Law - CompositionAp for ReleasableResource[F, *]") {
    LawsF
      .ApplicativeLaws
      .compositionAp[ReleasableResource[F, *], Int, Int, Int](
        genReleasableResourceFunctor[F](Ce2Resource.pure[F, Int]),
        Ce2Resource.pure(genA()),
        Ce2Resource.pure(genA()),
      )
      .use(result => F.pure(Assertions.assert(result)))
      .runToFuture
  }

  /////
  test("test ReleasableResource[F, *].map") {
    testMap[F](
      Ce2Resource.pure[F, Int],
      F.delay(_),
    )
      .handleError(err => Assertions.fail(s"Error: ${err.getMessage}"))
      .runToFuture
  }

  test("test ReleasableResource[F, *].ap") {
    implicit val resourceMaker: ResourceMaker[F] = Ce2ResourceMaker.maker[F]
    testAp[F](
      Ce2Resource.pure[F, Int],
      F.delay(_),
    ).handleError(err => Assertions.fail(s"Error: ${err.getMessage}")).runToFuture
  }

  def testMap[G[*]: UseResource](
    ctor: Int => ReleasableResource[G, Int],
    toF: Unit => G[Unit],
  ): G[Unit] = {
    val n        = RandomGens.genRandomIntWithMinMax(Int.MinValue, Int.MaxValue)
    val f        = genA()
    val resource = ctor(n)
    val expected = f(n)
    mapF[ReleasableResource[G, *]](resource)(f)
      .map(Assertions.assertEquals(_, expected))
      .use(toF)
  }

  def testAp[G[*]: ResourceMaker: UseResource](
    ctor: Int => ReleasableResource[G, Int],
    toF: Unit => G[Unit],
  ): G[Unit] = {
    val n        = RandomGens.genRandomIntWithMinMax(Int.MinValue, Int.MaxValue)
    val f        = genA()
    val resource = ctor(n)
    val expected = f(n)
    apF[ReleasableResource[G, *]](ResourceMaker[G].pure(f))(resource)
      .map(Assertions.assertEquals(_, expected))
      .use(toF)
  }

  def genReleasableResourceFunctor[G[*]](ctor: Int => ReleasableResource[G, Int]): ReleasableResource[G, Int] =
    ctor(RandomGens.genRandomIntWithMinMax(Int.MinValue, Int.MaxValue))

  val int2IntList: List[Int => Int] = List(_ * 2, _ + 100, _ / 2)

  def genA(): Int => Int = int2IntList(scala.util.Random.nextInt(int2IntList.length))

  def mapF[G[*]: Applicative](r: G[Int])(f: Int => Int) = r.map(f)

  def apF[G[*]: Applicative](r: G[Int => Int])(fa: G[Int]) = r.ap(fa)

}
