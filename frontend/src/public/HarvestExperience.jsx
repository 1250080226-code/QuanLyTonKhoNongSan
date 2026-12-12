import { useEffect, useRef } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownToLine, ArrowRight, ArrowUpFromLine, ClipboardCheck, Leaf, Warehouse } from 'lucide-react';

const stages = [
  { icon: ArrowDownToLine, title: 'Tiếp nhận', image: 'harvest-receiving.png', alt: 'Kiểm tra nông sản trong thùng khi tiếp nhận', text: 'Ghi nhận nguồn cung, ngày sản xuất và hạn dùng cho từng lô.' },
  { icon: Warehouse, title: 'Bảo quản', image: 'harvest-storage.png', alt: 'Nông sản được sắp xếp trong các thùng tại kho', text: 'Theo dõi vị trí kho và tình trạng chất lượng của nông sản.' },
  { icon: ArrowUpFromLine, title: 'Giao nhận', image: 'harvest-delivery.png', alt: 'Chuyển thùng nông sản lên phương tiện giao nhận', text: 'Ưu tiên lô phù hợp theo FEFO hoặc FIFO khi xuất kho.' },
  { icon: ClipboardCheck, title: 'Đối chiếu', image: 'harvest-inventory.png', alt: 'Kiểm đếm nông sản và đối chiếu bằng bảng ghi chép', text: 'Kiểm kê thực tế, ghi nhận hao hụt và tổng hợp báo cáo.' },
];

function HarvestStage({ stage, index }) {
  const Icon = stage.icon;
  return <li><figure className="harvest-stage-photo"><img src={`/images/${stage.image}`} alt={stage.alt} width="1536" height="1024" loading="lazy" decoding="async" /></figure><div><span className="harvest-stage-number">0{index + 1}</span><Icon size={22} strokeWidth={1.4} aria-hidden="true" /></div><h3>{stage.title}</h3><p>{stage.text}</p></li>;
}

function useHarvestMotion(root) {
  useEffect(() => {
    const element = root.current;
    const hero = element.querySelector('.harvest-hero');
    const journey = element.querySelector('.harvest-journey');
    const preference = window.matchMedia('(prefers-reduced-motion: reduce)');
    let frame = 0;
    const clamp = value => Math.max(0, Math.min(1, value));
    function draw() {
      frame = 0;
      const heroBox = hero.getBoundingClientRect();
      const journeyBox = journey.getBoundingClientRect();
      const heroProgress = preference.matches ? 0 : clamp(-heroBox.top / heroBox.height);
      const journeyProgress = preference.matches ? 1 : clamp((innerHeight * .85 - journeyBox.top) / (journeyBox.height * .8));
      element.style.setProperty('--harvest-shift', `${heroProgress * 64}px`);
      element.style.setProperty('--harvest-progress', String(heroProgress));
      element.style.setProperty('--journey-progress', String(journeyProgress));
    }
    function schedule() { if (!frame) frame = requestAnimationFrame(draw); }
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule);
    preference.addEventListener('change', schedule);
    schedule();
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener('scroll', schedule);
      window.removeEventListener('resize', schedule);
      preference.removeEventListener('change', schedule);
    };
  }, [root]);
}

export function HarvestExperience() {
  const root = useRef(null);
  useHarvestMotion(root);
  return <div className="harvest-experience" ref={root}>
    <section className="harvest-hero" aria-labelledby="public-title">
      <div className="harvest-landscape" aria-hidden="true"><img src="/images/harvest-dawn.png" width="1672" height="941" alt="" fetchpriority="high" decoding="async" /></div>
      <div className="harvest-veil" aria-hidden="true" />
      <div className="harvest-hero-top"><span><Leaf size={14} aria-hidden="true" />TỪ NÔNG TRẠI ĐẾN KHO</span><span>NGUỒN GỐC · QUY CÁCH · CHẤT LƯỢNG</span></div>
      <div className="harvest-heading"><p className="harvest-kicker">KẾT NỐI MÙA VỤ, GÌN GIỮ GIÁ TRỊ</p><h1 id="public-title">Giữ trọn<br /><em>giá trị mùa vụ.</em></h1><p className="harvest-lead">Tìm hiểu nông sản, quy cách đóng gói và thông tin chất lượng trong một không gian rõ ràng.</p><div className="harvest-hero-actions"><a href="#danh-muc" className="harvest-button">Khám phá nông sản<ArrowRight size={18} aria-hidden="true" /></a><Link to="/login" className="harvest-text-link">Không gian quản lý<ArrowRight size={16} aria-hidden="true" /></Link></div></div>
      <div className="harvest-wordmark" aria-hidden="true">NÔNG SẢN</div>
    </section>
    <section className="harvest-journey" id="hanh-trinh" aria-labelledby="harvest-journey-title">
      <div className="harvest-section-heading"><p className="harvest-kicker">01 / HÀNH TRÌNH NÔNG SẢN</p><div><h2 id="harvest-journey-title">Từng công đoạn.<br /><span>Cùng một dòng thông tin.</span></h2><p>Từ tiếp nhận đến giao nhận, phần mềm hỗ trợ theo dõi lô hàng, hạn sử dụng và số lượng để việc đối chiếu có căn cứ.</p></div></div>
      <svg className="harvest-route" viewBox="0 0 1000 110" fill="none" preserveAspectRatio="none" aria-hidden="true"><path d="M10 75 C140 75 120 25 285 25 S490 90 530 65 S720 20 775 35 S900 75 990 25" className="harvest-route-base" /><path d="M10 75 C140 75 120 25 285 25 S490 90 530 65 S720 20 775 35 S900 75 990 25" className="harvest-route-draw" pathLength="1" /></svg>
      <ol className="harvest-stages">{stages.map((stage, index) => <HarvestStage key={stage.title} stage={stage} index={index} />)}</ol>
      <p className="harvest-journey-note">Ảnh minh họa quy trình · Thông tin cụ thể của từng nông sản được công khai trong danh mục bên dưới.</p>
    </section>
  </div>;
}
