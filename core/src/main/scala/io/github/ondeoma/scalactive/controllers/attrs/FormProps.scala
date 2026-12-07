package io.github.ondeoma.scalactive.controllers.attrs

import org.scalajs.dom.*

import scala.scalajs.js

/**
 * フォーム部品の属性に合わせて、表示に使われるDOMプロパティも書き換えます.
 *
 * input の value・checked などの属性は「初期値」で、利用者が一度入力・クリックすると、
 * 属性を変えても表示(プロパティ)は変わらなくなります. そのため :value・:checked・:selected のバインドでは
 * プロパティも合わせて書き換えます. 値が同じなら代入しないため、入力中のカーソル位置は飛びません.
 */
object FormProps {

  /**
   * @param attr  属性名
   * @param value 属性の値(Noneは属性を外した場合)
   */
  def sync(ele: Element, attr: String, value: Option[String]): Unit = {
    attr.toLowerCase match {
      case "value" =>
        val v = value.getOrElse("")
        ele match {
          // file の value には空文字しか代入できない
          case i: HTMLInputElement => if (i.`type` != "file" && i.value != v) i.value = v
          case t: HTMLTextAreaElement => if (t.value != v) t.value = v
          case s: HTMLSelectElement => selectValue(s, v)
          case _ => ()
        }
      case "checked" =>
        ele match {
          case i: HTMLInputElement => if (i.checked != value.isDefined) i.checked = value.isDefined
          case _ => ()
        }
      case "selected" =>
        ele match {
          case o: HTMLOptionElement => if (o.selected != value.isDefined) o.selected = value.isDefined
          case _ => ()
        }
      case _ => ()
    }
  }

  private val WantedKey = "__scalactiveSelectValue"
  private val WatchedKey = "__scalactiveSelectWatched"

  /**
   * selectの値を選びます.
   *
   * 選択肢の無い値は選べません. v-forで作る選択肢はselectの後から足されるため、そのままでは先頭の選択肢が選ばれたままになります.
   * そこで選びたい値を覚えておき、選択肢が足されたり変わったりしたとき(MutationObserver)に選び直します.
   * 利用者が選び直したとき(change)は、その値を覚え直します(選択肢を作り直しても、利用者の選択に戻さないため).
   */
  def selectValue(s: HTMLSelectElement, v: String): Unit = {
    watch(s, v)
    if (s.value != v) s.value = v
  }

  /** 複数選択のselectで、値の一覧を選びます. 選択肢が後から足されたときの扱いは [[selectValue]] と同じです */
  def selectValues(s: HTMLSelectElement, vs: Seq[String]): Unit = {
    watch(s, js.Array(vs*))
    selectAll(s, vs.toSet)
  }

  /** 選びたい値(文字列、または複数選択なら文字列の配列)を覚え、初回は選択肢の変化と利用者の選択を見張ります */
  private def watch(s: HTMLSelectElement, wanted: js.Any): Unit = {
    val d = s.asInstanceOf[js.Dynamic]
    d.updateDynamic(WantedKey)(wanted)
    if (js.isUndefined(d.selectDynamic(WatchedKey))) {
      d.updateDynamic(WatchedKey)(true)
      s.addEventListener("change", (_: Event) => d.updateDynamic(WantedKey)(
        if (s.multiple) js.Array(selectedValues(s)*) else s.value
      ))
      new MutationObserver((_, _) => reselect(s)).observe(s, new MutationObserverInit {
        childList = true
        subtree = true
        attributes = true
        attributeFilter = js.Array("value")
      })
    }
  }

  private def options(s: HTMLSelectElement): Seq[HTMLOptionElement] =
    (0 until s.options.length).map(i => s.options(i))

  /** 選ばれている選択肢の値の一覧(複数選択のselect用) */
  def selectedValues(s: HTMLSelectElement): List[String] = options(s).filter(_.selected).map(_.value).toList

  /** 値の一覧に入る選択肢だけを選びます(選択が変わらない選択肢には代入しない) */
  private def selectAll(s: HTMLSelectElement, vs: Set[String]): Unit =
    options(s).foreach { o =>
      val sel = vs.contains(o.value)
      if (o.selected != sel) o.selected = sel
    }

  /** 覚えておいた値の選択肢ができていれば、それを選びます */
  private def reselect(s: HTMLSelectElement): Unit = {
    val w = s.asInstanceOf[js.Dynamic].selectDynamic(WantedKey)
    if (js.Array.isArray(w)) selectAll(s, w.asInstanceOf[js.Array[Any]].map(String.valueOf(_)).toSet)
    else if (!js.isUndefined(w)) {
      val v = String.valueOf(w)
      if (s.value != v && options(s).exists(_.value == v)) s.value = v
    }
  }

  /** 属性を付けて、プロパティも合わせます */
  def set(ele: Element, attr: String, value: String): Unit = {
    setAttr(ele, attr, value)
    sync(ele, attr, Some(value))
  }

  /** 属性を外して、プロパティも合わせます */
  def remove(ele: Element, attr: String): Unit = {
    removeAttr(ele, attr)
    sync(ele, attr, None)
  }

  private val XLinkNamespace = "http://www.w3.org/1999/xlink"

  /** SVGの `xlink:href` などは、解析したときと同じくxlinkの名前空間の属性にします */
  private def isXLink(ele: Element, attr: String): Boolean =
    attr.startsWith("xlink:") && ele.namespaceURI == io.github.ondeoma.scalactive.utils.SvgContext.SvgNamespace

  /** 属性を付けます(プロパティは変えない) */
  def setAttr(ele: Element, attr: String, value: String): Unit = {
    if (isXLink(ele, attr)) ele.setAttributeNS(XLinkNamespace, attr, value)
    else ele.setAttribute(attr, value)
  }

  /** 属性を外します(プロパティは変えない) */
  def removeAttr(ele: Element, attr: String): Unit = {
    if (isXLink(ele, attr)) ele.removeAttributeNS(XLinkNamespace, attr.drop("xlink:".length))
    else ele.removeAttribute(attr)
  }

}
