package vn.rikkei.cinemabox.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.cinemabox.common.DuplicateResourceException;
import vn.rikkei.cinemabox.common.PageResponse;
import vn.rikkei.cinemabox.common.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        if (request.email() != null && customerRepository.existsByEmail(request.email().trim())) {
            throw new DuplicateResourceException("Email " + request.email() + " đã tồn tại trong hệ thống");
        }

        String level = request.memberLevel();
        if (level != null && !level.isBlank()) {
            level = level.trim().toUpperCase();
            if (!level.equals("STANDARD") && !level.equals("GOLD")) {
                throw new IllegalArgumentException("memberLevel không hợp lệ: chỉ chấp nhận STANDARD hoặc GOLD");
            }
        } else {
            level = "STANDARD";
        }

        Customer customer = new Customer();
        customer.setFullName(request.fullName().trim());
        customer.setEmail(request.email().trim());
        customer.setPhone(request.phone() != null ? request.phone().trim() : null);
        customer.setMemberLevel(level);

        Customer saved = customerRepository.save(customer);
        return CustomerResponse.from(saved);
    }

    public CustomerResponse getById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng id=" + id));
        return CustomerResponse.from(customer);
    }

    public PageResponse<CustomerResponse> list(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("page không được nhỏ hơn 0");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size phải lớn hơn hoặc bằng 1");
        }

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("id").ascending());
        Page<Customer> customerPage = customerRepository.findAll(pageRequest);
        Page<CustomerResponse> dtoPage = customerPage.map(CustomerResponse::from);
        return PageResponse.from(dtoPage);
    }
}
